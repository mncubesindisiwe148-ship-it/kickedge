package com.kickedge.web;

import com.kickedge.domain.Enums;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Request/response shapes for the REST API, grouped in one namespace. */
public final class Dto {

    private Dto() {
    }

    // ---------------------------------------------------------------- auth

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 10, max = 100, message = "Use at least 10 characters.") String password,
            @NotBlank @Size(max = 80) String displayName,
            @AssertTrue(message = "You must confirm that you are 18 or older.") boolean confirmAdult) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record UserView(long id, String email, String displayName, String role, String plan,
                           Instant coolingOffUntil, Instant selfExcludedUntil, int analysesRemainingToday) {
    }

    public record AuthResponse(String token, UserView user) {
    }

    // --------------------------------------------------------------- model

    public record Scoreline(int home, int away, double probability) {
    }

    public record ModelOutput(String league, String home, String away,
                              double expectedHomeGoals, double expectedAwayGoals,
                              Map<String, Double> markets, List<Scoreline> topScores,
                              double[][] grid, double gridOther,
                              int homeGames, int awayGames, List<String> warnings) {
    }

    public record FixtureView(long id, String league, String leagueName, Instant kickoff,
                              String home, String away, String status, Integer homeGoals, Integer awayGoals,
                              double probHome, double probDraw, double probAway,
                              double probOver25, double probBtts,
                              double expectedHomeGoals, double expectedAwayGoals) {
    }

    /** Bookmaker prices that came with the fixtures file, keyed by market key. */
    public record OddsSnapshot(String bookmaker, Map<String, Double> lines, Instant updatedAt, String note) {
    }

    public record FixtureDetail(FixtureView fixture, ModelOutput model, OddsSnapshot odds) {
    }

    public record LeagueView(String code, String name, String country, int teams, long matches) {
    }

    public record TeamRatingView(String team, double attack, double defence, double netRating, int games) {
    }

    // ------------------------------------------------------------ analysis

    public record OddsLine(
            @NotBlank String marketKey,
            @NotNull @DecimalMin(value = "1.01", message = "Odds must be above 1.00") @DecimalMax("1000") BigDecimal odds) {
    }

    public record EvaluateRequest(
            Long fixtureId, String league, String home, String away,
            @NotBlank @Size(max = 40) String bookmaker,
            @NotEmpty @Size(max = 40) List<@Valid OddsLine> lines,
            @DecimalMin("0") @DecimalMax("100000000") BigDecimal bankroll) {
    }

    public record LineResult(String marketKey, String label, double odds,
                             double modelProbability, double pushProbability, double modelFairOdds,
                             double impliedProbability, Double marketFairProbability, Double modelVsMarket,
                             double expectedValue, Double stressTestedEv, double kellyFull,
                             Double suggestedStake, String verdict, List<String> notes) {
    }

    public record GroupResult(String group, String label, double overroundPct, boolean complete) {
    }

    public record EvaluateResponse(ModelOutput model, String bookmaker, List<LineResult> lines,
                                   List<GroupResult> groups, int analysesRemainingToday,
                                   List<String> warnings, String disclaimer) {
    }

    // ---------------------------------------------------------------- slip

    public record SlipLegRequest(
            @NotBlank @Size(max = 160) String label,
            @Size(max = 80) String fixtureKey,
            @NotNull @DecimalMin("1.01") @DecimalMax("1000") BigDecimal odds,
            @NotNull @DecimalMin("0.001") @DecimalMax("0.999") Double probability) {
    }

    public record SlipRequest(@NotEmpty @Size(max = 20) List<@Valid SlipLegRequest> legs) {
    }

    public record SlipImpactView(int index, String label, double legExpectedValue,
                                 double slipEvWithout, double evGain) {
    }

    public record SlipResponse(int legs, double combinedOdds, double combinedProbability, double fairOdds,
                               double expectedValue, double impliedProbability, double probabilityEdge,
                               double oneIn, boolean sameFixtureLegs, List<SlipImpactView> impacts,
                               Integer weakestLeg, List<String> warnings) {
    }

    // ---------------------------------------------------------------- bets

    public record CreateBetRequest(
            @Size(max = 20) String leagueCode,
            @Size(max = 80) String homeTeam,
            @Size(max = 80) String awayTeam,
            @NotBlank @Size(max = 40) String marketKey,
            @NotBlank @Size(max = 120) String selectionLabel,
            @NotBlank @Size(max = 40) String bookmaker,
            @NotNull @DecimalMin("1.01") @DecimalMax("100000") BigDecimal odds,
            @NotNull @DecimalMin("1") @DecimalMax("10000000") BigDecimal stake,
            @DecimalMin("0.001") @DecimalMax("0.999") Double modelProbability,
            @Size(max = 255) String note) {
    }

    public record SettleRequest(@NotNull Enums.BetStatus status,
                                @DecimalMin("1.01") @DecimalMax("100000") BigDecimal closingOdds) {
    }

    public record BetView(long id, String leagueCode, String homeTeam, String awayTeam, String marketKey,
                          String selectionLabel, String bookmaker, BigDecimal odds, BigDecimal stake,
                          Double modelProbability, String status, BigDecimal closingOdds,
                          Instant placedAt, Instant settledAt, String note, BigDecimal profit) {
    }

    public record CurvePoint(Instant at, double cumulativeProfit) {
    }

    public record BetStats(int totalBets, int openBets, int settledBets, int wins, int losses, int voids,
                           BigDecimal stakedSettled, BigDecimal returned, BigDecimal profit,
                           Double roiPct, Double hitRatePct, Double averageOdds,
                           Double averageModelEdgePct, Double averageClvPct, BigDecimal openExposure,
                           List<CurvePoint> curve) {
    }

    // ----------------------------------------------------------- safe play

    public record SetLimitRequest(@NotNull Enums.LimitPeriod period,
                                  @DecimalMin("1") @DecimalMax("10000000") BigDecimal amount) {
    }

    public record CoolOffRequest(@NotNull @Min(1) @Max(30) Integer days) {
    }

    public record SelfExcludeRequest(@NotNull Integer days, @AssertTrue(message = "Please confirm.") boolean confirm) {
    }

    public record LimitView(String period, BigDecimal amount, BigDecimal pendingAmount, boolean pendingRemoval,
                            Instant pendingFrom, BigDecimal staked) {
    }

    public record Helpline(String name, String phone, String url, String note) {
    }

    public record SafePlayView(List<LimitView> limits, Instant coolingOffUntil, Instant selfExcludedUntil,
                               List<Helpline> helplines, String note) {
    }

    // -------------------------------------------------------- track record

    public record CalibrationBucket(double lower, double upper, double meanPredicted,
                                    double observedFrequency, int count) {
    }

    public record TrackRecordView(int sample, double brierScore, double baselineBrier, double skillScore,
                                  double logLoss, double topPickAccuracy,
                                  List<CalibrationBucket> calibration, Instant asOf, String explanation) {
    }

    // --------------------------------------------------------------- admin

    public record ImportReport(int inserted, int updated, int skipped, List<String> errors) {
    }

    public record SetResultRequest(@Min(0) @Max(30) int homeGoals, @Min(0) @Max(30) int awayGoals) {
    }

    public record AdminUserView(long id, String email, String displayName, String role, String plan,
                                boolean enabled, Instant createdAt) {
    }

    public record UpdateUserRequest(Enums.Plan plan, Boolean enabled) {
    }

    // ---------------------------------------------------------------- meta

    public record MetaView(String appName, int minAge, List<String> bookmakers,
                           Map<String, Integer> limits, String disclaimer, List<Helpline> helplines) {
    }
}
