package com.kickedge.service;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.Enums;
import com.kickedge.domain.Fixture;
import com.kickedge.domain.League;
import com.kickedge.domain.MatchResult;
import com.kickedge.engine.LeagueRatings;
import com.kickedge.engine.MatchPredictor;
import com.kickedge.engine.RatingFitter;
import com.kickedge.repo.FixtureRepository;
import com.kickedge.repo.LeagueRepository;
import com.kickedge.repo.MatchResultRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dev/demo only (kickedge.demo-data=true). Builds a fictional league from
 * SYNTHETIC results so every screen works without a data feed. The 'DEMO'
 * league is labelled as synthetic everywhere and must never be switched on in
 * production.
 */
@Component
@Order(10)
@ConditionalOnProperty(prefix = "kickedge", name = "demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String CODE = "DEMO";

    private static final String[] TEAMS = {
            "Marina Rovers", "Harbour City", "Coastline United", "Bluff Athletic", "Ridge Wanderers",
            "Sugarcane FC", "Umhlanga Stars", "Tidewater FC", "Midlands Lions", "Karoo Rangers",
            "Baobab City", "Berea Albion"};
    private static final double[] ATTACK = {1.40, 1.25, 1.18, 1.05, 1.10, 0.98, 0.92, 1.00, 0.85, 0.80, 0.72, 0.78};
    private static final double[] DEFENCE = {0.72, 0.88, 0.80, 0.95, 1.02, 0.90, 1.08, 1.10, 1.00, 1.18, 1.25, 1.30};

    private final LeagueRepository leagues;
    private final MatchResultRepository results;
    private final FixtureRepository fixtures;
    private final ModelService model;
    private final FixtureService fixtureService;
    private final KickEdgeProperties props;
    private final Clock clock;
    private final ZoneId zone;

    public DemoDataSeeder(LeagueRepository leagues, MatchResultRepository results, FixtureRepository fixtures,
                          ModelService model, FixtureService fixtureService, KickEdgeProperties props,
                          Clock clock, ZoneId appZone) {
        this.leagues = leagues;
        this.results = results;
        this.fixtures = fixtures;
        this.model = model;
        this.fixtureService = fixtureService;
        this.props = props;
        this.clock = clock;
        this.zone = appZone;
    }

    private record Match(int home, int away, LocalDate date, int hg, int ag) {
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (leagues.existsById(CODE)) {
            return;
        }
        leagues.save(new League(CODE, "Demo League (synthetic data)", "Demo"));
        Random rnd = new Random(2026);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        final double mu = 1.15;
        final double gamma = 1.30;

        // Three double round-robins in random order, spread over the last ~330 days.
        List<int[]> pairs = new ArrayList<>();
        for (int cycle = 0; cycle < 3; cycle++) {
            List<int[]> round = new ArrayList<>();
            for (int h = 0; h < TEAMS.length; h++) {
                for (int a = 0; a < TEAMS.length; a++) {
                    if (h != a) {
                        round.add(new int[] {h, a});
                    }
                }
            }
            Collections.shuffle(round, rnd);
            pairs.addAll(round);
        }
        List<Match> matches = new ArrayList<>();
        int total = pairs.size();
        for (int i = 0; i < total; i++) {
            int[] p = pairs.get(i);
            LocalDate date = today.minusDays(330).plusDays((long) i * 329 / (total - 1));
            int hg = poisson(rnd, mu * gamma * ATTACK[p[0]] * DEFENCE[p[1]]);
            int ag = poisson(rnd, mu * ATTACK[p[1]] * DEFENCE[p[0]]);
            matches.add(new Match(p[0], p[1], date, hg, ag));
        }

        LocalDate cutoff = today.minusDays(45);
        KickEdgeProperties.Model cfg = props.model();
        List<RatingFitter.Game> train = new ArrayList<>();
        for (Match m : matches) {
            if (m.date().isBefore(cutoff)) {
                train.add(new RatingFitter.Game(TEAMS[m.home()], TEAMS[m.away()], m.hg(), m.ag(), m.date()));
            }
        }
        LeagueRatings frozen = RatingFitter.fit(train, cutoff, cfg.decayPerDay(), cfg.shrink(), cfg.iterations());

        for (Match m : matches) {
            String home = TEAMS[m.home()];
            String away = TEAMS[m.away()];
            results.save(new MatchResult(CODE, m.date(), home, away, m.hg(), m.ag()));
            if (!m.date().isBefore(cutoff)) {
                // Out-of-sample: predicted from ratings that had not seen this match.
                Fixture f = new Fixture(CODE,
                        LocalDateTime.of(m.date(), LocalTime.of(17, 0)).atZone(zone).toInstant(), home, away);
                MatchPredictor.Prediction pred = MatchPredictor.predict(frozen, home, away, cfg.rho(), cfg.maxGoals());
                f.snapshot(pred.grid().homeWin(), pred.grid().draw(), pred.grid().awayWin(),
                        f.getKickoff().minusSeconds(3600));
                f.setStatus(Enums.FixtureStatus.FINISHED);
                f.setHomeGoals(m.hg());
                f.setAwayGoals(m.ag());
                fixtures.save(f);
            }
        }

        // Upcoming matchdays: everyone plays on each of four dates.
        int[] offsets = {1, 4, 8, 11};
        for (int round = 0; round < offsets.length; round++) {
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < TEAMS.length; i++) {
                order.add(i);
            }
            Collections.shuffle(order, rnd);
            for (int k = 0; k < TEAMS.length; k += 2) {
                int h = order.get(k);
                int a = order.get(k + 1);
                LocalTime t = LocalTime.of(15, 0).plusHours((k / 2 % 3) * 2L);
                fixtures.save(new Fixture(CODE,
                        LocalDateTime.of(today.plusDays(offsets[round]), t).atZone(zone).toInstant(),
                        TEAMS[h], TEAMS[a]));
            }
        }
        model.refitAll();
        fixtureService.refreshSnapshots();
        log.warn("Demo league '{}' seeded with SYNTHETIC data. Never enable kickedge.demo-data in production.", CODE);
    }

    private static int poisson(Random r, double lambda) {
        double limit = Math.exp(-lambda);
        double p = 1.0;
        int k = 0;
        do {
            k++;
            p *= r.nextDouble();
        } while (p > limit);
        return k - 1;
    }
}
