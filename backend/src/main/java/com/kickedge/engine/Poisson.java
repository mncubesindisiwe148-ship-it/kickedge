package com.kickedge.engine;

/** Poisson probability mass function with a cached log-factorial table. */
public final class Poisson {

    private static final double[] LOG_FACTORIAL = new double[171];

    static {
        LOG_FACTORIAL[0] = 0.0;
        for (int i = 1; i < LOG_FACTORIAL.length; i++) {
            LOG_FACTORIAL[i] = LOG_FACTORIAL[i - 1] + Math.log(i);
        }
    }

    private Poisson() {
    }

    public static double pmf(int k, double lambda) {
        if (k < 0 || k >= LOG_FACTORIAL.length) {
            return 0.0;
        }
        if (lambda <= 0) {
            return k == 0 ? 1.0 : 0.0;
        }
        return Math.exp(k * Math.log(lambda) - lambda - LOG_FACTORIAL[k]);
    }
}
