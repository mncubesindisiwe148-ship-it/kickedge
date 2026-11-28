package com.kickedge.service;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.AppUser;
import com.kickedge.domain.Enums;
import com.kickedge.domain.StakeLimit;
import com.kickedge.repo.BetRepository;
import com.kickedge.repo.StakeLimitRepository;
import com.kickedge.repo.UserRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Responsible-gambling controls: self-set staking limits (tighten at once,
 * loosen after a delay), cooling-off and self-exclusion. Exclusion and
 * cooling-off block analysis and bet logging server-side.
 */
@Service
public class SafePlayService {

    private static final Set<Integer> COOL_OFF_DAYS = Set.of(1, 7, 14, 30);
    private static final Set<Integer> EXCLUDE_DAYS = Set.of(30, 90, 180, 365);

    private final UserRepository users;
    private final StakeLimitRepository limits;
    private final BetRepository bets;
    private final KickEdgeProperties props;
    private final Clock clock;
    private final ZoneId zone;

    public SafePlayService(UserRepository users, StakeLimitRepository limits, BetRepository bets,
                           KickEdgeProperties props, Clock clock, ZoneId appZone) {
        this.users = users;
        this.limits = limits;
        this.bets = bets;
        this.props = props;
        this.clock = clock;
        this.zone = appZone;
    }

    public void assertAllowed(AppUser u) {
        Instant now = clock.instant();
        if (u.getSelfExcludedUntil() != null && u.getSelfExcludedUntil().isAfter(now)) {
            throw ApiException.forbidden("SELF_EXCLUDED",
                    "You are self-excluded until " + u.getSelfExcludedUntil() + ". Analysis tools are switched off.");
        }
        if (u.getCoolingOffUntil() != null && u.getCoolingOffUntil().isAfter(now)) {
            throw ApiException.forbidden("COOLING_OFF",
                    "You are in a cooling-off break until " + u.getCoolingOffUntil() + ".");
        }
    }

    Instant windowStart(Enums.LimitPeriod period) {
        LocalDate d = clock.instant().atZone(zone).toLocalDate();
        LocalDate start = switch (period) {
            case DAILY -> d;
            case WEEKLY -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTHLY -> d.withDayOfMonth(1);
        };
        return start.atStartOfDay(zone).toInstant();
    }

    private List<StakeLimit> liveLimits(long userId) {
        Instant now = clock.instant();
        List<StakeLimit> list = limits.findByUserId(userId);
        for (StakeLimit l : list) {
            if (l.applyPending(now)) {
                limits.save(l);
            }
        }
        return list;
    }

    @Transactional
    public Dto.SafePlayView view(long userId) {
        AppUser u = users.require(userId);
        List<StakeLimit> live = liveLimits(userId);
        List<Dto.LimitView> out = new ArrayList<>();
        for (Enums.LimitPeriod p : Enums.LimitPeriod.values()) {
            StakeLimit l = live.stream().filter(x -> x.getPeriod() == p).findFirst().orElse(null);
            BigDecimal staked = bets.stakedSince(userId, windowStart(p));
            out.add(new Dto.LimitView(p.name(),
                    l == null ? null : l.getAmount(),
                    l == null ? null : l.getPendingAmount(),
                    l != null && l.isPendingRemoval(),
                    l == null ? null : l.getPendingFrom(),
                    staked));
        }
        return new Dto.SafePlayView(out, u.getCoolingOffUntil(), u.getSelfExcludedUntil(),
                Compliance.HELPLINES, Compliance.SAFE_PLAY_NOTE);
    }

    @Transactional
    public Dto.SafePlayView setLimit(long userId, Dto.SetLimitRequest req) {
        users.require(userId);
        Instant now = clock.instant();
        Duration delay = props.safePlay().limitIncreaseDelay();
        StakeLimit l = limits.findByUserIdAndPeriod(userId, req.period())
                .orElseGet(() -> new StakeLimit(userId, req.period()));
        l.applyPending(now);
        BigDecimal current = l.getAmount();
        BigDecimal wanted = req.amount();
        if (wanted == null) {
            if (current == null) {
                l.clearPending();
            } else {
                l.schedule(null, true, now.plus(delay));
            }
        } else if (current == null || wanted.compareTo(current) <= 0) {
            l.setAmount(wanted);
            l.clearPending();
        } else {
            l.schedule(wanted, false, now.plus(delay));
        }
        limits.save(l);
        return view(userId);
    }

    @Transactional
    public Dto.SafePlayView coolOff(long userId, int days) {
        if (!COOL_OFF_DAYS.contains(days)) {
            throw ApiException.badRequest("Choose a cooling-off period of 1, 7, 14 or 30 days.");
        }
        AppUser u = users.require(userId);
        Instant until = clock.instant().plus(Duration.ofDays(days));
        if (u.getCoolingOffUntil() == null || until.isAfter(u.getCoolingOffUntil())) {
            u.setCoolingOffUntil(until);
            users.save(u);
        }
        return view(userId);
    }

    @Transactional
    public Dto.SafePlayView selfExclude(long userId, int days) {
        if (!EXCLUDE_DAYS.contains(days)) {
            throw ApiException.badRequest("Choose a self-exclusion period of 30, 90, 180 or 365 days.");
        }
        AppUser u = users.require(userId);
        Instant until = clock.instant().plus(Duration.ofDays(days));
        if (u.getSelfExcludedUntil() == null || until.isAfter(u.getSelfExcludedUntil())) {
            u.setSelfExcludedUntil(until);
            users.save(u);
        }
        return view(userId);
    }

    /** Smallest headroom across the user's live limits, if any limit is set. */
    @Transactional
    public Optional<BigDecimal> remainingAllowance(long userId) {
        BigDecimal best = null;
        for (StakeLimit l : liveLimits(userId)) {
            if (l.getAmount() == null) {
                continue;
            }
            BigDecimal left = l.getAmount().subtract(bets.stakedSince(userId, windowStart(l.getPeriod())))
                    .max(BigDecimal.ZERO);
            if (best == null || left.compareTo(best) < 0) {
                best = left;
            }
        }
        return Optional.ofNullable(best);
    }

    @Transactional
    public void assertStakeWithinLimits(long userId, BigDecimal stake) {
        for (StakeLimit l : liveLimits(userId)) {
            if (l.getAmount() == null) {
                continue;
            }
            BigDecimal staked = bets.stakedSince(userId, windowStart(l.getPeriod()));
            if (staked.add(stake).compareTo(l.getAmount()) > 0) {
                throw new ApiException(HttpStatus.CONFLICT, "LIMIT_EXCEEDED",
                        "This stake would take you over your " + l.getPeriod().name().toLowerCase()
                                + " limit of R" + l.getAmount().toPlainString() + " (you have logged R"
                                + staked.toPlainString() + " so far). Take a break, or review your limits.");
            }
        }
    }
}
