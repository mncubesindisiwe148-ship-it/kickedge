package com.kickedge.engine;

/** Turns fitted league ratings into a full score distribution for one match. */
public final class MatchPredictor {

    public record Prediction(ScoreGrid grid, double lambdaHome, double lambdaAway,
                             int homeGames, int awayGames, boolean homeKnown, boolean awayKnown) {
    }

    private MatchPredictor() {
    }

    public static Prediction predict(LeagueRatings ratings, String home, String away, double rho, int maxGoals) {
        double[] lam = ratings.expectedGoals(home, away);
        double lh = clamp(lam[0], 0.15, 5.0);
        double la = clamp(lam[1], 0.15, 5.0);
        ScoreGrid grid = ScoreGrid.build(lh, la, rho, maxGoals);
        LeagueRatings.TeamStrength h = ratings.get(home);
        LeagueRatings.TeamStrength a = ratings.get(away);
        return new Prediction(grid, lh, la,
                h == null ? 0 : h.games(), a == null ? 0 : a.games(), h != null, a != null);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
