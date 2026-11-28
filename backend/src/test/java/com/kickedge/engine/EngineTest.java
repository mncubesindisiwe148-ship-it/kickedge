package com.kickedge.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class EngineTest {

    @Test
    void outcomeProbabilitiesSumToOne() {
        ScoreGrid g = ScoreGrid.build(1.5, 1.1, -0.08, 10);
        assertEquals(1.0, g.homeWin() + g.draw() + g.awayWin(), 1e-9);
        assertTrue(g.btts() > 0 && g.btts() < 1);
    }

    @Test
    void symmetricTeamsAreEven() {
        ScoreGrid g = ScoreGrid.build(1.3, 1.3, -0.08, 10);
        assertEquals(g.homeWin(), g.awayWin(), 1e-9);
    }

    @Test
    void negativeRhoRaisesDraws() {
        assertTrue(ScoreGrid.build(1.3, 1.3, -0.08, 10).draw() > ScoreGrid.build(1.3, 1.3, 0.0, 10).draw());
    }

    @Test
    void drawNoBetSplitsIntoWinPushLose() {
        ScoreGrid g = ScoreGrid.build(1.5, 1.1, -0.08, 10);
        MarketKey.Outcome o = MarketKey.outcome(g, "DNB_HOME");
        assertEquals(1.0, o.win() + o.push() + o.lose(), 1e-9);
        assertEquals(g.draw(), o.push(), 1e-9);
    }

    @Test
    void marketKeyValidation() {
        assertTrue(MarketKey.isValid("OU_2.5_OVER"));
        assertFalse(MarketKey.isValid("OU_2.0_OVER"));
        assertFalse(MarketKey.isValid("NOPE"));
        assertThrows(IllegalArgumentException.class, () -> MarketKey.outcome(ScoreGrid.build(1, 1, 0, 8), "X"));
    }

    @Test
    void marginRemoval() {
        double[] odds = {2.10, 3.40, 3.60};
        assertTrue(OddsMath.overround(odds) > 0);
        assertEquals(1.0, java.util.Arrays.stream(OddsMath.fairPower(odds)).sum(), 1e-9);
        assertTrue(OddsMath.fairPower(odds)[2] < OddsMath.fairProportional(odds)[2]);
    }

    @Test
    void kellyIsZeroWithoutEdge() {
        assertEquals(0.0, OddsMath.kelly(0.4, 2.0), 1e-12);
        assertTrue(OddsMath.kelly(0.6, 2.0) > 0.19);
    }

    @Test
    void fitterBeatsClimatologyOutOfSample() {
        Random rnd = new Random(7);
        int n = 18;
        double[] ta = new double[n];
        double[] td = new double[n];
        for (int i = 0; i < n; i++) {
            ta[i] = Math.exp(rnd.nextGaussian() * 0.25);
            td[i] = Math.exp(rnd.nextGaussian() * 0.25);
        }
        List<RatingFitter.Game> train = new ArrayList<>();
        List<int[]> test = new ArrayList<>();
        LocalDate start = LocalDate.of(2025, 8, 1);
        int day = 0;
        for (int round = 0; round < 3; round++) {
            for (int h = 0; h < n; h++) {
                for (int a = 0; a < n; a++) {
                    if (h == a) {
                        continue;
                    }
                    int hg = sample(rnd, 1.15 * 1.3 * ta[h] * td[a]);
                    int ag = sample(rnd, 1.15 * ta[a] * td[h]);
                    day++;
                    if (round < 2) {
                        train.add(new RatingFitter.Game("T" + h, "T" + a, hg, ag, start.plusDays(day / 2)));
                    } else {
                        test.add(new int[] {h, a, hg, ag});
                    }
                }
            }
        }
        LeagueRatings lr = RatingFitter.fit(train, start.plusDays(day / 2), 0.0, 4.0, 100);
        double[] freq = new double[3];
        for (int[] t : test) {
            freq[t[2] > t[3] ? 0 : t[2] == t[3] ? 1 : 2]++;
        }
        double brier = 0;
        double base = 0;
        for (int[] t : test) {
            MatchPredictor.Prediction p = MatchPredictor.predict(lr, "T" + t[0], "T" + t[1], -0.05, 10);
            double[] pr = {p.grid().homeWin(), p.grid().draw(), p.grid().awayWin()};
            int o = t[2] > t[3] ? 0 : t[2] == t[3] ? 1 : 2;
            for (int k = 0; k < 3; k++) {
                double y = k == o ? 1 : 0;
                brier += (pr[k] - y) * (pr[k] - y);
                double c = freq[k] / test.size();
                base += (c - y) * (c - y);
            }
        }
        assertNotNull(lr.get("T0"));
        assertTrue(brier < base, "model " + brier + " should beat climatology " + base);
    }

    @Test
    void slipFlagsWeakestLegAndSameFixture() {
        SlipMath.SlipResult r = SlipMath.evaluate(List.of(
                new SlipMath.Leg("A", "f1", 2.0, 0.55),
                new SlipMath.Leg("B", "f2", 1.8, 0.50),
                new SlipMath.Leg("C", "f3", 2.5, 0.35)));
        assertEquals(9.0, r.combinedOdds(), 1e-9);
        assertEquals(0.09625, r.combinedProbability(), 1e-9);
        assertEquals(Integer.valueOf(2), r.weakestLeg());
        assertFalse(r.sameFixtureLegs());
        assertTrue(SlipMath.evaluate(List.of(new SlipMath.Leg("A", "f1", 2.0, 0.5),
                new SlipMath.Leg("B", "f1", 2.0, 0.5))).sameFixtureLegs());
    }

    private static int sample(Random r, double lambda) {
        double l = Math.exp(-lambda);
        double p = 1;
        int k = 0;
        do {
            k++;
            p *= r.nextDouble();
        } while (p > l);
        return k - 1;
    }
}
