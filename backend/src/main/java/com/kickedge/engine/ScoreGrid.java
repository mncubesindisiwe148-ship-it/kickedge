package com.kickedge.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Joint distribution of the final score. Independent Poisson goals with the
 * Dixon-Coles (1997) low-score correction, renormalised over a finite grid.
 */
public final class ScoreGrid {

    public record Scoreline(int home, int away, double probability) {
    }

    private final double[][] p;
    private final int maxGoals;
    private final double lambdaHome;
    private final double lambdaAway;

    private ScoreGrid(double[][] p, int maxGoals, double lambdaHome, double lambdaAway) {
        this.p = p;
        this.maxGoals = maxGoals;
        this.lambdaHome = lambdaHome;
        this.lambdaAway = lambdaAway;
    }

    public static ScoreGrid build(double lambdaHome, double lambdaAway, double rho, int maxGoals) {
        if (!(lambdaHome > 0) || !(lambdaAway > 0) || maxGoals < 4) {
            throw new IllegalArgumentException("lambdas must be positive and maxGoals >= 4");
        }
        double[][] g = new double[maxGoals + 1][maxGoals + 1];
        double sum = 0;
        for (int h = 0; h <= maxGoals; h++) {
            for (int a = 0; a <= maxGoals; a++) {
                double v = Poisson.pmf(h, lambdaHome) * Poisson.pmf(a, lambdaAway)
                        * tau(h, a, lambdaHome, lambdaAway, rho);
                g[h][a] = v;
                sum += v;
            }
        }
        for (int h = 0; h <= maxGoals; h++) {
            for (int a = 0; a <= maxGoals; a++) {
                g[h][a] /= sum;
            }
        }
        return new ScoreGrid(g, maxGoals, lambdaHome, lambdaAway);
    }

    static double tau(int h, int a, double lh, double la, double rho) {
        double t;
        if (h == 0 && a == 0) {
            t = 1 - lh * la * rho;
        } else if (h == 0 && a == 1) {
            t = 1 + lh * rho;
        } else if (h == 1 && a == 0) {
            t = 1 + la * rho;
        } else if (h == 1 && a == 1) {
            t = 1 - rho;
        } else {
            t = 1.0;
        }
        return Math.max(0.0, t);
    }

    public int maxGoals() {
        return maxGoals;
    }

    public double lambdaHome() {
        return lambdaHome;
    }

    public double lambdaAway() {
        return lambdaAway;
    }

    public double at(int home, int away) {
        if (home < 0 || away < 0 || home > maxGoals || away > maxGoals) {
            return 0.0;
        }
        return p[home][away];
    }

    public double homeWin() {
        double s = 0;
        for (int h = 0; h <= maxGoals; h++) {
            for (int a = 0; a < h; a++) {
                s += p[h][a];
            }
        }
        return s;
    }

    public double draw() {
        double s = 0;
        for (int i = 0; i <= maxGoals; i++) {
            s += p[i][i];
        }
        return s;
    }

    public double awayWin() {
        double s = 0;
        for (int a = 0; a <= maxGoals; a++) {
            for (int h = 0; h < a; h++) {
                s += p[h][a];
            }
        }
        return s;
    }

    /** Probability that total goals strictly exceed the (x.5) line. */
    public double totalOver(double line) {
        double s = 0;
        for (int h = 0; h <= maxGoals; h++) {
            for (int a = 0; a <= maxGoals; a++) {
                if (h + a > line) {
                    s += p[h][a];
                }
            }
        }
        return s;
    }

    public double btts() {
        double s = 0;
        for (int h = 1; h <= maxGoals; h++) {
            for (int a = 1; a <= maxGoals; a++) {
                s += p[h][a];
            }
        }
        return s;
    }

    public double homeCleanSheet() {
        double s = 0;
        for (int h = 0; h <= maxGoals; h++) {
            s += p[h][0];
        }
        return s;
    }

    public double awayCleanSheet() {
        double s = 0;
        for (int a = 0; a <= maxGoals; a++) {
            s += p[0][a];
        }
        return s;
    }

    public List<Scoreline> topScorelines(int n) {
        List<Scoreline> all = new ArrayList<>();
        for (int h = 0; h <= maxGoals; h++) {
            for (int a = 0; a <= maxGoals; a++) {
                all.add(new Scoreline(h, a, p[h][a]));
            }
        }
        all.sort(Comparator.comparingDouble(Scoreline::probability).reversed());
        return new ArrayList<>(all.subList(0, Math.min(n, all.size())));
    }

    /** Copy of the top-left size x size block (for heat-maps). */
    public double[][] block(int size) {
        int s = Math.min(size, maxGoals + 1);
        double[][] out = new double[s][s];
        for (int h = 0; h < s; h++) {
            System.arraycopy(p[h], 0, out[h], 0, s);
        }
        return out;
    }
}
