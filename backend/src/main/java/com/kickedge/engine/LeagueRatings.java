package com.kickedge.engine;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fitted league model: expected goals = mu * gamma * attack(home) * defence(away)
 * for the home side and mu * attack(away) * defence(home) for the away side.
 * A defence value above 1 means a leaky defence.
 */
public final class LeagueRatings {

    public record TeamStrength(String team, double attack, double defence, int games, double weightedGames) {
    }

    private final double mu;
    private final double gamma;
    private final Map<String, TeamStrength> teams;

    public LeagueRatings(double mu, double gamma, Map<String, TeamStrength> teams) {
        this.mu = mu;
        this.gamma = gamma;
        this.teams = Collections.unmodifiableMap(new LinkedHashMap<>(teams));
    }

    public static LeagueRatings empty() {
        return new LeagueRatings(1.2, 1.3, Map.of());
    }

    /** Baseline goals for an average away side. */
    public double mu() {
        return mu;
    }

    /** Home-advantage multiplier on goals. */
    public double homeAdvantage() {
        return gamma;
    }

    public Map<String, TeamStrength> teams() {
        return teams;
    }

    public TeamStrength get(String team) {
        return teams.get(team);
    }

    /** Returns {homeLambda, awayLambda}; unknown teams are treated as league average. */
    public double[] expectedGoals(String home, String away) {
        TeamStrength h = teams.get(home);
        TeamStrength a = teams.get(away);
        double ha = h == null ? 1.0 : h.attack();
        double hd = h == null ? 1.0 : h.defence();
        double aa = a == null ? 1.0 : a.attack();
        double ad = a == null ? 1.0 : a.defence();
        return new double[] {mu * gamma * ha * ad, mu * aa * hd};
    }
}
