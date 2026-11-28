package com.kickedge.service;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.engine.LeagueRatings;
import com.kickedge.engine.MatchPredictor;
import com.kickedge.engine.RatingFitter;
import com.kickedge.engine.ScoreGrid;
import com.kickedge.repo.FixtureRepository;
import com.kickedge.repo.LeagueRepository;
import com.kickedge.repo.MatchResultRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/** Owns the fitted league ratings (cached) and turns them into match predictions. */
@Service
public class ModelService {

    private static final double[] OU_LINES = {0.5, 1.5, 2.5, 3.5, 4.5};
    private static final int HEATMAP_SIZE = 7;

    private final MatchResultRepository results;
    private final FixtureRepository fixtures;
    private final LeagueRepository leagues;
    private final KickEdgeProperties props;
    private final Clock clock;
    private final ZoneId zone;
    private final ConcurrentHashMap<String, LeagueRatings> cache = new ConcurrentHashMap<>();

    public ModelService(MatchResultRepository results, FixtureRepository fixtures, LeagueRepository leagues,
                        KickEdgeProperties props, Clock clock, ZoneId appZone) {
        this.results = results;
        this.fixtures = fixtures;
        this.leagues = leagues;
        this.props = props;
        this.clock = clock;
        this.zone = appZone;
    }

    public void requireLeague(String league) {
        if (league == null || !leagues.existsById(league)) {
            throw ApiException.notFound("Unknown league: " + league);
        }
    }

    public LeagueRatings ratings(String league) {
        return cache.computeIfAbsent(league, this::fit);
    }

    public void refit(String league) {
        cache.remove(league);
    }

    public void refitAll() {
        cache.clear();
    }

    private LeagueRatings fit(String league) {
        List<RatingFitter.Game> games = results.findByLeagueCodeOrderByMatchDateAsc(league).stream()
                .map(m -> new RatingFitter.Game(m.getHomeTeam(), m.getAwayTeam(),
                        m.getHomeGoals(), m.getAwayGoals(), m.getMatchDate()))
                .toList();
        KickEdgeProperties.Model m = props.model();
        return RatingFitter.fit(games, LocalDate.now(clock.withZone(zone)), m.decayPerDay(), m.shrink(), m.iterations());
    }

    public MatchPredictor.Prediction predict(String league, String home, String away) {
        return MatchPredictor.predict(ratings(league), home, away, props.model().rho(), props.model().maxGoals());
    }

    public List<String> teams(String league) {
        TreeSet<String> set = new TreeSet<>();
        set.addAll(results.homeTeams(league));
        set.addAll(results.awayTeams(league));
        set.addAll(fixtures.homeTeams(league));
        set.addAll(fixtures.awayTeams(league));
        return new ArrayList<>(set);
    }

    public List<Dto.TeamRatingView> table(String league) {
        LeagueRatings r = ratings(league);
        List<Dto.TeamRatingView> out = new ArrayList<>();
        for (LeagueRatings.TeamStrength t : r.teams().values()) {
            out.add(new Dto.TeamRatingView(t.team(), t.attack(), t.defence(),
                    r.mu() * (t.attack() - t.defence()), t.games()));
        }
        out.sort(Comparator.comparingDouble(Dto.TeamRatingView::netRating).reversed());
        return out;
    }

    /** Every market the UI can price, keyed by canonical market key. */
    public Map<String, Double> marketMap(ScoreGrid g) {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("1X2_HOME", g.homeWin());
        m.put("1X2_DRAW", g.draw());
        m.put("1X2_AWAY", g.awayWin());
        m.put("DC_1X", g.homeWin() + g.draw());
        m.put("DC_X2", g.awayWin() + g.draw());
        m.put("DC_12", g.homeWin() + g.awayWin());
        m.put("DNB_HOME", g.homeWin() / (g.homeWin() + g.awayWin()));
        m.put("DNB_AWAY", g.awayWin() / (g.homeWin() + g.awayWin()));
        m.put("BTTS_YES", g.btts());
        m.put("BTTS_NO", 1.0 - g.btts());
        for (double line : OU_LINES) {
            double over = g.totalOver(line);
            m.put("OU_" + line + "_OVER", over);
            m.put("OU_" + line + "_UNDER", 1.0 - over);
        }
        return m;
    }

    public Dto.ModelOutput output(String league, String home, String away, MatchPredictor.Prediction p) {
        ScoreGrid g = p.grid();
        double[][] block = g.block(HEATMAP_SIZE);
        double inBlock = 0;
        for (double[] row : block) {
            for (double v : row) {
                inBlock += v;
            }
        }
        List<Dto.Scoreline> top = g.topScorelines(6).stream()
                .map(s -> new Dto.Scoreline(s.home(), s.away(), s.probability())).toList();
        List<String> warnings = new ArrayList<>();
        int min = props.model().minGames();
        if (!p.homeKnown()) {
            warnings.add(home + " has no results in the model: league-average strength is assumed.");
        } else if (p.homeGames() < min) {
            warnings.add(home + " has only " + p.homeGames() + " matches in the model: treat its rating with caution.");
        }
        if (!p.awayKnown()) {
            warnings.add(away + " has no results in the model: league-average strength is assumed.");
        } else if (p.awayGames() < min) {
            warnings.add(away + " has only " + p.awayGames() + " matches in the model: treat its rating with caution.");
        }
        return new Dto.ModelOutput(league, home, away, p.lambdaHome(), p.lambdaAway(), marketMap(g), top,
                block, Math.max(0.0, 1.0 - inBlock), p.homeGames(), p.awayGames(), warnings);
    }
}
