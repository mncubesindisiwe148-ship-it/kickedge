package com.kickedge.engine;

/** Bookmaker-price arithmetic: margins, fair probabilities and Kelly staking. */
public final class OddsMath {

    private OddsMath() {
    }

    /** Sum of inverse odds minus one: the bookmaker's built-in margin (overround). */
    public static double overround(double[] odds) {
        double s = 0;
        for (double o : odds) {
            s += 1.0 / o;
        }
        return s - 1.0;
    }

    /** Simple proportional normalisation of the inverse odds. */
    public static double[] fairProportional(double[] odds) {
        double s = 0;
        for (double o : odds) {
            s += 1.0 / o;
        }
        double[] out = new double[odds.length];
        for (int i = 0; i < odds.length; i++) {
            out[i] = (1.0 / odds[i]) / s;
        }
        return out;
    }

    /**
     * Power method: finds c such that sum((1/o)^c) = 1. It removes more margin
     * from long shots than from favourites, which matches how books load prices
     * (the favourite-longshot bias). Falls back to proportional if there is no
     * margin to remove.
     */
    public static double[] fairPower(double[] odds) {
        double s = 0;
        for (double o : odds) {
            s += 1.0 / o;
        }
        if (s <= 1.0 + 1e-12) {
            return fairProportional(odds);
        }
        double lo = 1.0;
        double hi = 60.0;
        for (int i = 0; i < 200; i++) {
            double mid = (lo + hi) / 2;
            double t = 0;
            for (double o : odds) {
                t += Math.pow(1.0 / o, mid);
            }
            if (t > 1.0) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double c = (lo + hi) / 2;
        double[] out = new double[odds.length];
        double total = 0;
        for (int i = 0; i < odds.length; i++) {
            out[i] = Math.pow(1.0 / odds[i], c);
            total += out[i];
        }
        for (int i = 0; i < out.length; i++) {
            out[i] /= total;
        }
        return out;
    }

    /** Full-Kelly fraction of bankroll for a simple win/lose bet (0 if no edge). */
    public static double kelly(double winProbability, double decimalOdds) {
        double b = decimalOdds - 1.0;
        if (b <= 0) {
            return 0.0;
        }
        double f = (winProbability * b - (1.0 - winProbability)) / b;
        return Math.max(0.0, f);
    }
}
