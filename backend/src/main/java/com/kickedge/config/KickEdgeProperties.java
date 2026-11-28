package com.kickedge.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "kickedge")
public record KickEdgeProperties(
        String zone,
        String importZone,
        boolean demoData,
        Jwt jwt,
        Cors cors,
        Admin admin,
        Model model,
        Plans plans,
        SafePlay safePlay,
        RateLimit rateLimit) {

    public record Jwt(String secret, Duration ttl, String issuer) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Admin(String email, String password) {
    }

    public record Model(double decayPerDay, double shrink, int iterations, double rho, int maxGoals,
                        int minGames, double minEdge, double kellyFraction, double maxStakePct,
                        double modelWeight) {
    }

    public record Plans(int freeDailyAnalyses, int freeMaxSlipLegs, int proMaxSlipLegs) {
    }

    public record SafePlay(Duration limitIncreaseDelay) {
    }

    public record RateLimit(int authPerMinute, int apiPerMinute) {
    }
}
