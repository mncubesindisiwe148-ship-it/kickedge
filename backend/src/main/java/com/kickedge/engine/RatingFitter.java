package com.kickedge.engine;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fits attack/defence strengths with an iterative Maher-style Poisson model.
 * Matches are weighted by exp(-decay * ageInDays) so recent form counts more,
 * and every team is shrunk towards the league average with a pseudo-count so a
 * handful of results cannot produce extreme ratings.
 */
public final class RatingFitter {

    public record Game(String home, String away, int homeGoals, int awayGoals, LocalDate date) {
    }

    private RatingFitter() {
    }

    public static LeagueRatings fit(List<Game> games, LocalDate asOf, double decayPerDay,
                                    double shrink, int iterations) {
        if (games.isEmpty()) {
            return LeagueRatings.empty();
        }
        Map<String, Integer> idx = new LinkedHashMap<>();
        for (Game g : games) {
            idx.putIfAbsent(g.home(), idx.size());
            idx.putIfAbsent(g.away(), idx.size());
        }
        int n = idx.size();
        int m = games.size();
        int[] hi = new int[m];
        int[] ai = new int[m];
        double[] w = new double[m];
        double[] hg = new double[m];
        double[] ag = new double[m];
        int[] played = new int[n];
        double[] weighted = new double[n];
        double totalW = 0;
        double sumHome = 0;
        double sumAway = 0;
        for (int k = 0; k < m; k++) {
            Game g = games.get(k);
            hi[k] = idx.get(g.home());
            ai[k] = idx.get(g.away());
            long days = Math.max(0, ChronoUnit.DAYS.between(g.date(), asOf));
            w[k] = Math.exp(-decayPerDay * days);
            hg[k] = g.homeGoals();
            ag[k] = g.awayGoals();
            played[hi[k]]++;
            played[ai[k]]++;
            weighted[hi[k]] += w[k];
            weighted[ai[k]] += w[k];
            totalW += w[k];
            sumHome += w[k] * hg[k];
            sumAway += w[k] * ag[k];
        }
        double mu = Math.max(0.2, sumAway / totalW);
        double gamma = sumAway > 0 ? Math.max(0.5, sumHome / sumAway) : 1.3;
        double[] a = new double[n];
        double[] d = new double[n];
        java.util.Arrays.fill(a, 1.0);
        java.util.Arrays.fill(d, 1.0);

        for (int it = 0; it < iterations; it++) {
            double[] num = new double[n];
            double[] den = new double[n];
            for (int k = 0; k < m; k++) {
                num[hi[k]] += w[k] * hg[k];
                den[hi[k]] += w[k] * mu * gamma * d[ai[k]];
                num[ai[k]] += w[k] * ag[k];
                den[ai[k]] += w[k] * mu * d[hi[k]];
            }
            for (int i = 0; i < n; i++) {
                a[i] = (num[i] + shrink) / (den[i] + shrink);
            }
            normalise(a);

            num = new double[n];
            den = new double[n];
            for (int k = 0; k < m; k++) {
                num[hi[k]] += w[k] * ag[k];
                den[hi[k]] += w[k] * mu * a[ai[k]];
                num[ai[k]] += w[k] * hg[k];
                den[ai[k]] += w[k] * mu * gamma * a[hi[k]];
            }
            for (int i = 0; i < n; i++) {
                d[i] = (num[i] + shrink) / (den[i] + shrink);
            }
            normalise(d);

            double awayNum = 0;
            double awayDen = 0;
            for (int k = 0; k < m; k++) {
                awayNum += w[k] * ag[k];
                awayDen += w[k] * a[ai[k]] * d[hi[k]];
            }
            if (awayDen > 0 && awayNum > 0) {
                mu = awayNum / awayDen;
            }
            double homeNum = 0;
            double homeDen = 0;
            for (int k = 0; k < m; k++) {
                homeNum += w[k] * hg[k];
                homeDen += w[k] * mu * a[hi[k]] * d[ai[k]];
            }
            if (homeDen > 0 && homeNum > 0) {
                gamma = homeNum / homeDen;
            }
        }

        Map<String, LeagueRatings.TeamStrength> out = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : idx.entrySet()) {
            int i = e.getValue();
            out.put(e.getKey(), new LeagueRatings.TeamStrength(e.getKey(), a[i], d[i], played[i], weighted[i]));
        }
        return new LeagueRatings(mu, gamma, out);
    }

    private static void normalise(double[] x) {
        double mean = 0;
        for (double v : x) {
            mean += v;
        }
        mean /= x.length;
        if (mean <= 0) {
            return;
        }
        for (int i = 0; i < x.length; i++) {
            x[i] /= mean;
        }
    }
}
