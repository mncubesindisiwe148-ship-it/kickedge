package com.kickedge.service;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.AppUser;
import com.kickedge.domain.Enums;
import com.kickedge.repo.UserRepository;
import com.kickedge.web.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Daily analysis quota for the free plan. PRO and ADMIN are unlimited (-1). */
@Service
public class QuotaService {

    private final UserRepository users;
    private final KickEdgeProperties props;
    private final Clock clock;
    private final ZoneId zone;

    public QuotaService(UserRepository users, KickEdgeProperties props, Clock clock, ZoneId appZone) {
        this.users = users;
        this.props = props;
        this.clock = clock;
        this.zone = appZone;
    }

    public boolean unlimited(AppUser u) {
        return u.getPlan() == Enums.Plan.PRO || u.getRole() == Enums.Role.ADMIN;
    }

    public int remaining(AppUser u) {
        if (unlimited(u)) {
            return -1;
        }
        int limit = props.plans().freeDailyAnalyses();
        LocalDate today = LocalDate.now(clock.withZone(zone));
        int used = today.equals(u.getUsageDate()) ? u.getUsageCount() : 0;
        return Math.max(0, limit - used);
    }

    public int maxSlipLegs(AppUser u) {
        return unlimited(u) ? props.plans().proMaxSlipLegs() : props.plans().freeMaxSlipLegs();
    }

    /** Spends one analysis and returns how many remain today (-1 = unlimited). */
    @Transactional
    public int consume(long userId) {
        AppUser u = users.require(userId);
        if (unlimited(u)) {
            return -1;
        }
        int limit = props.plans().freeDailyAnalyses();
        LocalDate today = LocalDate.now(clock.withZone(zone));
        if (!today.equals(u.getUsageDate())) {
            u.setUsageDate(today);
            u.setUsageCount(0);
        }
        if (u.getUsageCount() >= limit) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "QUOTA_EXCEEDED",
                    "You have used your " + limit + " free analyses for today. Upgrade to PRO for unlimited use.");
        }
        u.setUsageCount(u.getUsageCount() + 1);
        users.save(u);
        return limit - u.getUsageCount();
    }
}
