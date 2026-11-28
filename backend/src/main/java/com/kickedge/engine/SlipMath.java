package com.kickedge.engine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Accumulator maths. Legs are assumed independent unless two legs come from the
 * same fixture, in which case the result is flagged because the product of
 * probabilities is then not a valid price.
 */
public final class SlipMath {

    public record Leg(String label, String fixtureKey, double odds, double probability) {
    }

    public record LegImpact(int index, String label, double legExpectedValue, double slipEvWithout, double evGain) {
    }

    public record SlipResult(double combinedOdds, double combinedProbability, double fairOdds,
                             double expectedValue, double impliedProbability, double probabilityEdge,
                             double oneIn, boolean sameFixtureLegs, List<LegImpact> impacts,
                             Integer weakestLeg) {
    }

    private SlipMath() {
    }

    public static SlipResult evaluate(List<Leg> legs) {
        if (legs.isEmpty()) {
            throw new IllegalArgumentException("A slip needs at least one leg");
        }
        double odds = 1.0;
        double prob = 1.0;
        Set<String> seen = new HashSet<>();
        boolean dup = false;
        for (Leg l : legs) {
            odds *= l.odds();
            prob *= l.probability();
            if (l.fixtureKey() != null && !seen.add(l.fixtureKey())) {
                dup = true;
            }
        }
        double ev = prob * odds - 1.0;
        double implied = 1.0 / odds;
        List<LegImpact> impacts = new ArrayList<>();
        Integer weakest = null;
        if (legs.size() > 1) {
            double bestGain = 1e-12;
            for (int i = 0; i < legs.size(); i++) {
                Leg l = legs.get(i);
                double evWithout = (prob / l.probability()) * (odds / l.odds()) - 1.0;
                double gain = evWithout - ev;
                impacts.add(new LegImpact(i, l.label(), l.probability() * l.odds() - 1.0, evWithout, gain));
                if (gain > bestGain) {
                    bestGain = gain;
                    weakest = i;
                }
            }
        } else {
            Leg l = legs.get(0);
            impacts.add(new LegImpact(0, l.label(), l.probability() * l.odds() - 1.0, 0.0, 0.0));
        }
        return new SlipResult(odds, prob, prob > 0 ? 1.0 / prob : Double.POSITIVE_INFINITY, ev, implied,
                prob - implied, prob > 0 ? 1.0 / prob : Double.POSITIVE_INFINITY, dup, impacts, weakest);
    }
}
