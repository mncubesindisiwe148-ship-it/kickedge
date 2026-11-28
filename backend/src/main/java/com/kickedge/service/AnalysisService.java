package com.kickedge.service;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.AppUser;
import com.kickedge.domain.Fixture;
import com.kickedge.engine.MarketKey;
import com.kickedge.engine.MatchPredictor;
import com.kickedge.engine.OddsMath;
import com.kickedge.engine.ScoreGrid;
import com.kickedge.repo.UserRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Compares the model with prices the user typed in from their bookmaker:
 * margin X-ray, edge, expected value, a market-blended stress test and a
 * capped fractional-Kelly stake.
 */
@Service
public class AnalysisService {

    private final UserRepository users;
    private final QuotaService quota;
    private final SafePlayService safePlay;
    private final ModelService model;
    private final FixtureService fixtures;
    private final KickEdgeProperties props;

    public AnalysisService(UserRepository users, QuotaService quota, SafePlayService safePlay,
                           ModelService model, FixtureService fixtures, KickEdgeProperties props) {
        this.users = users;
        this.quota = quota;
        this.safePlay = safePlay;
        this.model = model;
        this.fixtures = fixtures;
        this.props = props;
    }

    public Dto.EvaluateResponse evaluate(long userId, Dto.EvaluateRequest req) {
        AppUser user = users.require(userId);
        safePlay.assertAllowed(user);

        String league;
        String home;
        String away;
        if (req.fixtureId() != null) {
            Fixture f = fixtures.require(req.fixtureId());
            league = f.getLeagueCode();
            home = f.getHomeTeam();
            away = f.getAwayTeam();
        } else {
            league = req.league();
            home = req.home();
            away = req.away();
            if (league == null || home == null || away == null || home.isBlank() || away.isBlank()) {
                throw ApiException.badRequest("Choose a fixture, or a league with a home and away team.");
            }
            if (home.equals(away)) {
                throw ApiException.badRequest("Home and away team must be different.");
            }
            model.requireLeague(league);
        }

        Map<String, Double> odds = new LinkedHashMap<>();
        for (Dto.OddsLine line : req.lines()) {
            String key = line.marketKey().trim().toUpperCase(Locale.ROOT);
            if (!MarketKey.isValid(key)) {
                throw ApiException.badRequest("Unsupported market: " + line.marketKey());
            }
            if (odds.put(key, line.odds().doubleValue()) != null) {
                throw ApiException.badRequest("Market entered twice: " + key);
            }
        }

        // Validation passed: only now spend a unit of the daily quota.
        int remaining = quota.consume(userId);

        MatchPredictor.Prediction p = model.predict(league, home, away);
        ScoreGrid g = p.grid();
        Dto.ModelOutput out = model.output(league, home, away, p);

        Map<String, Double> fair = new HashMap<>();
        List<Dto.GroupResult> groups = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String key : odds.keySet()) {
            seen.add(MarketKey.group(key));
        }
        for (String grp : seen) {
            List<String> members = MarketKey.groupMembers(grp);
            if (members.isEmpty() || !members.stream().allMatch(odds::containsKey)) {
                continue;
            }
            double[] o = members.stream().mapToDouble(odds::get).toArray();
            double[] fp = OddsMath.fairPower(o);
            for (int i = 0; i < members.size(); i++) {
                fair.put(members.get(i), fp[i]);
            }
            groups.add(new Dto.GroupResult(grp, MarketKey.groupLabel(grp), OddsMath.overround(o) * 100.0, true));
        }

        KickEdgeProperties.Model cfg = props.model();
        boolean dataOk = p.homeGames() >= cfg.minGames() && p.awayGames() >= cfg.minGames();
        BigDecimal bankroll = req.bankroll();
        Optional<BigDecimal> allowance = safePlay.remainingAllowance(userId);

        List<Dto.LineResult> lines = new ArrayList<>();
        for (Map.Entry<String, Double> e : odds.entrySet()) {
            String key = e.getKey();
            double o = e.getValue();
            MarketKey.Outcome oc = MarketKey.outcome(g, key);
            double win = oc.win();
            double push = oc.push();
            double lose = oc.lose();
            double ev = win * (o - 1.0) - lose;
            double fairOdds = win > 1e-9 ? Math.min(1000.0, 1.0 + lose / win) : 1000.0;
            double comparable = (win + lose) > 0 ? win / (win + lose) : 0.0;
            Double mf = fair.get(key);
            Double vs = mf == null ? null : comparable - mf;
            Double stress = null;
            if (mf != null && push == 0.0) {
                double w = cfg.modelWeight();
                double blended = w * comparable + (1.0 - w) * mf;
                stress = blended * o - 1.0;
            }
            double kelly = ev > 0 ? ev / (o - 1.0) : 0.0;

            List<String> notes = new ArrayList<>();
            String verdict;
            if (ev >= cfg.minEdge() && dataOk && (stress == null || stress > 0)) {
                verdict = "VALUE";
            } else if (ev > 0) {
                verdict = "LEAN";
            } else {
                verdict = "PASS";
            }
            if (ev > 0 && !dataOk) {
                notes.add("Thin data for at least one team, so the edge is unreliable.");
            }
            if (ev > 0 && stress != null && stress <= 0) {
                notes.add("The edge disappears when the model is blended with the market price.");
            }
            if (ev > 0.25) {
                notes.add("An edge this large usually means the model is missing something (injuries, line-ups, "
                        + "motivation). Check team news before trusting it.");
            }
            if (push > 0) {
                notes.add("Stake is refunded on a draw, so expected value accounts for the refund.");
            }

            Double suggested = null;
            if ("VALUE".equals(verdict) && bankroll != null && bankroll.signum() > 0) {
                double frac = Math.min(kelly * cfg.kellyFraction(), cfg.maxStakePct());
                BigDecimal stake = bankroll.multiply(BigDecimal.valueOf(frac)).setScale(0, RoundingMode.DOWN);
                if (allowance.isPresent() && stake.compareTo(allowance.get()) > 0) {
                    stake = allowance.get().setScale(0, RoundingMode.DOWN);
                    notes.add("Stake capped by your Safer Play limit.");
                }
                if (stake.signum() > 0) {
                    suggested = stake.doubleValue();
                }
            }

            lines.add(new Dto.LineResult(key, MarketKey.label(key, home, away), o, win, push, fairOdds,
                    1.0 / o, mf, vs, ev, stress, kelly, suggested, verdict, notes));
        }

        List<String> warnings = new ArrayList<>(out.warnings());
        warnings.add("Probabilities come from past results only. They cannot see injuries, suspensions, "
                + "rotation, weather or motivation.");

        return new Dto.EvaluateResponse(out, req.bookmaker(), lines, groups, remaining, warnings,
                Compliance.DISCLAIMER);
    }
}
