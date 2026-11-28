package com.kickedge.service;

import com.kickedge.domain.AppUser;
import com.kickedge.domain.Bet;
import com.kickedge.domain.Enums;
import com.kickedge.repo.BetRepository;
import com.kickedge.repo.UserRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The user's bet journal: log, settle, delete open entries and measure results. */
@Service
public class BetService {

    private final BetRepository bets;
    private final UserRepository users;
    private final SafePlayService safePlay;
    private final Clock clock;

    public BetService(BetRepository bets, UserRepository users, SafePlayService safePlay, Clock clock) {
        this.bets = bets;
        this.users = users;
        this.safePlay = safePlay;
        this.clock = clock;
    }

    @Transactional
    public Dto.BetView create(long userId, Dto.CreateBetRequest r) {
        AppUser user = users.require(userId);
        safePlay.assertAllowed(user);
        safePlay.assertStakeWithinLimits(userId, r.stake());
        Bet b = new Bet();
        b.setUserId(userId);
        b.setLeagueCode(r.leagueCode());
        b.setHomeTeam(r.homeTeam());
        b.setAwayTeam(r.awayTeam());
        b.setMarketKey(r.marketKey());
        b.setSelectionLabel(r.selectionLabel());
        b.setBookmaker(r.bookmaker());
        b.setOdds(r.odds());
        b.setStake(r.stake().setScale(2, RoundingMode.HALF_UP));
        b.setModelProbability(r.modelProbability());
        b.setStatus(Enums.BetStatus.OPEN);
        b.setPlacedAt(clock.instant());
        b.setNote(r.note());
        return view(bets.save(b));
    }

    @Transactional(readOnly = true)
    public List<Dto.BetView> list(long userId) {
        return bets.findByUserIdOrderByPlacedAtDesc(userId).stream().map(this::view).toList();
    }

    @Transactional
    public Dto.BetView settle(long userId, long id, Dto.SettleRequest r) {
        Bet b = bets.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Bet not found"));
        if (b.getStatus() != Enums.BetStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_SETTLED", "This bet is already settled.");
        }
        if (r.status() == Enums.BetStatus.OPEN) {
            throw ApiException.badRequest("Choose WON, LOST or VOID.");
        }
        b.setStatus(r.status());
        b.setSettledAt(clock.instant());
        b.setClosingOdds(r.closingOdds());
        return view(bets.save(b));
    }

    /** Only open entries can be removed; settled history is kept so results stay honest. */
    @Transactional
    public void delete(long userId, long id) {
        Bet b = bets.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Bet not found"));
        if (b.getStatus() != Enums.BetStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, "SETTLED_LOCKED", "Settled bets cannot be deleted.");
        }
        bets.delete(b);
    }

    @Transactional(readOnly = true)
    public Dto.BetStats stats(long userId) {
        List<Bet> all = bets.findByUserIdOrderByPlacedAtDesc(userId);
        int open = 0;
        int wins = 0;
        int losses = 0;
        int voids = 0;
        BigDecimal staked = BigDecimal.ZERO;
        BigDecimal returned = BigDecimal.ZERO;
        BigDecimal exposure = BigDecimal.ZERO;
        double oddsSum = 0;
        int oddsN = 0;
        double edgeSum = 0;
        int edgeN = 0;
        double clvSum = 0;
        int clvN = 0;
        List<Bet> settledForCurve = new ArrayList<>();

        for (Bet b : all) {
            switch (b.getStatus()) {
                case OPEN -> {
                    open++;
                    exposure = exposure.add(b.getStake());
                }
                case WON -> {
                    wins++;
                    staked = staked.add(b.getStake());
                    returned = returned.add(b.getStake().multiply(b.getOdds()));
                    settledForCurve.add(b);
                }
                case LOST -> {
                    losses++;
                    staked = staked.add(b.getStake());
                    settledForCurve.add(b);
                }
                case VOID -> voids++;
            }
            if (b.getStatus() != Enums.BetStatus.VOID) {
                oddsSum += b.getOdds().doubleValue();
                oddsN++;
            }
            if (b.getModelProbability() != null) {
                edgeSum += (b.getModelProbability() * b.getOdds().doubleValue() - 1.0) * 100.0;
                edgeN++;
            }
            if (b.getClosingOdds() != null && b.getClosingOdds().signum() > 0) {
                clvSum += (b.getOdds().doubleValue() / b.getClosingOdds().doubleValue() - 1.0) * 100.0;
                clvN++;
            }
        }
        returned = returned.setScale(2, RoundingMode.HALF_UP);
        BigDecimal profit = returned.subtract(staked);
        Double roi = staked.signum() > 0
                ? profit.doubleValue() / staked.doubleValue() * 100.0 : null;
        Double hit = (wins + losses) > 0 ? 100.0 * wins / (wins + losses) : null;

        settledForCurve.sort(Comparator.comparing(Bet::getSettledAt));
        List<Dto.CurvePoint> curve = new ArrayList<>();
        double running = 0;
        for (Bet b : settledForCurve) {
            running += b.getStatus() == Enums.BetStatus.WON
                    ? b.getStake().multiply(b.getOdds().subtract(BigDecimal.ONE)).doubleValue()
                    : -b.getStake().doubleValue();
            curve.add(new Dto.CurvePoint(b.getSettledAt(), Math.round(running * 100.0) / 100.0));
        }

        return new Dto.BetStats(all.size(), open, wins + losses + voids, wins, losses, voids,
                staked, returned, profit, roi, hit,
                oddsN > 0 ? oddsSum / oddsN : null,
                edgeN > 0 ? edgeSum / edgeN : null,
                clvN > 0 ? clvSum / clvN : null,
                exposure, curve);
    }

    private Dto.BetView view(Bet b) {
        BigDecimal profit = switch (b.getStatus()) {
            case WON -> b.getStake().multiply(b.getOdds().subtract(BigDecimal.ONE)).setScale(2, RoundingMode.HALF_UP);
            case LOST -> b.getStake().negate();
            default -> BigDecimal.ZERO;
        };
        return new Dto.BetView(b.getId(), b.getLeagueCode(), b.getHomeTeam(), b.getAwayTeam(), b.getMarketKey(),
                b.getSelectionLabel(), b.getBookmaker(), b.getOdds(), b.getStake(), b.getModelProbability(),
                b.getStatus().name(), b.getClosingOdds(), b.getPlacedAt(), b.getSettledAt(), b.getNote(), profit);
    }
}
