package com.kickedge.service;

import com.kickedge.domain.Enums;
import com.kickedge.domain.Fixture;
import com.kickedge.domain.League;
import com.kickedge.domain.MatchResult;
import com.kickedge.engine.MatchPredictor;
import com.kickedge.engine.ScoreGrid;
import com.kickedge.repo.FixtureRepository;
import com.kickedge.repo.LeagueRepository;
import com.kickedge.repo.MatchResultRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FixtureService {

    private final FixtureRepository fixtures;
    private final LeagueRepository leagues;
    private final MatchResultRepository results;
    private final ModelService model;
    private final Clock clock;
    private final ZoneId zone;

    public FixtureService(FixtureRepository fixtures, LeagueRepository leagues, MatchResultRepository results,
                          ModelService model, Clock clock, ZoneId appZone) {
        this.fixtures = fixtures;
        this.leagues = leagues;
        this.results = results;
        this.model = model;
        this.clock = clock;
        this.zone = appZone;
    }

    @Transactional(readOnly = true)
    public List<Dto.FixtureView> upcoming(String league, int days) {
        Instant now = clock.instant();
        Instant from = now.minus(Duration.ofHours(3));
        Instant to = now.plus(Duration.ofDays(Math.max(1, Math.min(days, 30))));
        List<Fixture> list = (league == null || league.isBlank())
                ? fixtures.findByStatusAndKickoffBetweenOrderByKickoffAsc(Enums.FixtureStatus.SCHEDULED, from, to)
                : fixtures.findByLeagueCodeAndStatusAndKickoffBetweenOrderByKickoffAsc(
                league, Enums.FixtureStatus.SCHEDULED, from, to);
        Map<String, String> names = leagueNames();
        return list.stream().map(f -> view(f, names)).toList();
    }

    @Transactional(readOnly = true)
    public Dto.FixtureDetail detail(long id) {
        Fixture f = fixtures.findById(id).orElseThrow(() -> ApiException.notFound("Fixture not found"));
        MatchPredictor.Prediction p = model.predict(f.getLeagueCode(), f.getHomeTeam(), f.getAwayTeam());
        Dto.OddsSnapshot odds = null;
        if (f.hasBetwayOdds()) {
            Map<String, Double> lines = new java.util.LinkedHashMap<>();
            lines.put("1X2_HOME", f.getOddsBwHome());
            lines.put("1X2_DRAW", f.getOddsBwDraw());
            lines.put("1X2_AWAY", f.getOddsBwAway());
            odds = new Dto.OddsSnapshot("Betway", lines, f.getOddsUpdatedAt(),
                    "Prices come from the imported fixtures file and may be out of date. "
                            + "Check them against the live price on Betway before you rely on them.");
        }
        return new Dto.FixtureDetail(view(f, leagueNames()),
                model.output(f.getLeagueCode(), f.getHomeTeam(), f.getAwayTeam(), p), odds);
    }

    public Fixture require(long id) {
        return fixtures.findById(id).orElseThrow(() -> ApiException.notFound("Fixture not found"));
    }

    private Map<String, String> leagueNames() {
        Map<String, String> names = new HashMap<>();
        for (League l : leagues.findAll()) {
            names.put(l.getCode(), l.getName());
        }
        return names;
    }

    private Dto.FixtureView view(Fixture f, Map<String, String> names) {
        MatchPredictor.Prediction p = model.predict(f.getLeagueCode(), f.getHomeTeam(), f.getAwayTeam());
        ScoreGrid g = p.grid();
        return new Dto.FixtureView(f.getId(), f.getLeagueCode(),
                names.getOrDefault(f.getLeagueCode(), f.getLeagueCode()), f.getKickoff(),
                f.getHomeTeam(), f.getAwayTeam(), f.getStatus().name(), f.getHomeGoals(), f.getAwayGoals(),
                g.homeWin(), g.draw(), g.awayWin(), g.totalOver(2.5), g.btts(), p.lambdaHome(), p.lambdaAway());
    }

    /** Admin: record a final score, store it as history and refit the league. */
    @Transactional
    public void setResult(long id, int homeGoals, int awayGoals) {
        Fixture f = require(id);
        if (f.getStatus() == Enums.FixtureStatus.FINISHED) {
            throw ApiException.badRequest("A result is already recorded for this fixture.");
        }
        f.setStatus(Enums.FixtureStatus.FINISHED);
        f.setHomeGoals(homeGoals);
        f.setAwayGoals(awayGoals);
        fixtures.save(f);
        LocalDate date = f.getKickoff().atZone(zone).toLocalDate();
        if (!results.existsByLeagueCodeAndMatchDateAndHomeTeamAndAwayTeam(
                f.getLeagueCode(), date, f.getHomeTeam(), f.getAwayTeam())) {
            results.save(new MatchResult(f.getLeagueCode(), date, f.getHomeTeam(), f.getAwayTeam(),
                    homeGoals, awayGoals));
        }
        model.refit(f.getLeagueCode());
    }

    /** Used by result imports: closes the scheduled fixture that matches an imported result. */
    @Transactional
    public void settleMatching(String league, LocalDate date, String home, String away, int hg, int ag) {
        for (Fixture f : fixtures.findByLeagueCodeAndHomeTeamAndAwayTeamAndStatus(
                league, home, away, Enums.FixtureStatus.SCHEDULED)) {
            LocalDate kickoffDate = f.getKickoff().atZone(zone).toLocalDate();
            if (Math.abs(ChronoUnit.DAYS.between(kickoffDate, date)) <= 1) {
                f.setStatus(Enums.FixtureStatus.FINISHED);
                f.setHomeGoals(hg);
                f.setAwayGoals(ag);
                fixtures.save(f);
            }
        }
    }

    /** Admin: scheduled fixtures whose kickoff has passed and still need a score. */
    @Transactional(readOnly = true)
    public List<Dto.FixtureView> awaitingResult() {
        Map<String, String> names = leagueNames();
        return fixtures.findByStatusAndKickoffBeforeOrderByKickoffAsc(Enums.FixtureStatus.SCHEDULED, clock.instant())
                .stream().map(f -> view(f, names)).toList();
    }

    /** Refreshes pre-kickoff probability snapshots for matches in the next 72 hours. */
    @Transactional
    public int refreshSnapshots() {
        Instant now = clock.instant();
        int n = 0;
        for (Fixture f : fixtures.findByStatusAndKickoffBetweenOrderByKickoffAsc(
                Enums.FixtureStatus.SCHEDULED, now, now.plus(Duration.ofHours(72)))) {
            if (f.getPredictedAt() == null || f.getPredictedAt().isBefore(now.minus(Duration.ofHours(3)))) {
                MatchPredictor.Prediction p = model.predict(f.getLeagueCode(), f.getHomeTeam(), f.getAwayTeam());
                f.snapshot(p.grid().homeWin(), p.grid().draw(), p.grid().awayWin(), now);
                fixtures.save(f);
                n++;
            }
        }
        return n;
    }
}
