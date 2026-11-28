package com.kickedge.service;

import com.kickedge.domain.AppUser;
import com.kickedge.engine.SlipMath;
import com.kickedge.repo.UserRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class SlipService {

    private final UserRepository users;
    private final QuotaService quota;
    private final SafePlayService safePlay;

    public SlipService(UserRepository users, QuotaService quota, SafePlayService safePlay) {
        this.users = users;
        this.quota = quota;
        this.safePlay = safePlay;
    }

    public Dto.SlipResponse evaluate(long userId, Dto.SlipRequest req) {
        AppUser user = users.require(userId);
        safePlay.assertAllowed(user);
        int max = quota.maxSlipLegs(user);
        if (req.legs().size() > max) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "SLIP_LIMIT",
                    "Your plan allows up to " + max + " legs per slip. Upgrade to PRO for longer slips.");
        }
        List<SlipMath.Leg> legs = req.legs().stream()
                .map(l -> new SlipMath.Leg(l.label(), l.fixtureKey(), l.odds().doubleValue(), l.probability()))
                .toList();
        SlipMath.SlipResult r = SlipMath.evaluate(legs);

        List<String> warnings = new ArrayList<>();
        if (r.sameFixtureLegs()) {
            warnings.add("Two legs come from the same match. Their outcomes are correlated, so the combined "
                    + "probability here is unreliable. Bookmakers price these as bet builders.");
        }
        if (legs.size() >= 5) {
            warnings.add("Long accumulators multiply the bookmaker's margin on every leg and rarely land. "
                    + "Expect to lose most of the time.");
        }
        if (r.expectedValue() < 0) {
            warnings.add("This slip has negative expected value on the model's numbers.");
        }

        List<Dto.SlipImpactView> impacts = r.impacts().stream()
                .map(i -> new Dto.SlipImpactView(i.index(), i.label(), i.legExpectedValue(),
                        i.slipEvWithout(), i.evGain()))
                .toList();
        return new Dto.SlipResponse(legs.size(), r.combinedOdds(), r.combinedProbability(), r.fairOdds(),
                r.expectedValue(), r.impliedProbability(), r.probabilityEdge(), r.oneIn(),
                r.sameFixtureLegs(), impacts, r.weakestLeg(), warnings);
    }
}
