package com.kickedge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "fixture")
public class Fixture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String leagueCode;

    @Column(nullable = false)
    private Instant kickoff;

    @Column(nullable = false)
    private String homeTeam;

    @Column(nullable = false)
    private String awayTeam;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Enums.FixtureStatus status = Enums.FixtureStatus.SCHEDULED;

    private Integer homeGoals;
    private Integer awayGoals;

    /** Pre-kickoff snapshot of the model, kept so the public track record is honest. */
    private Double probHome;
    private Double probDraw;
    private Double probAway;
    private Instant predictedAt;

    /** Betway 1X2 prices as published in the imported fixtures file; may be out of date. */
    private Double oddsBwHome;
    private Double oddsBwDraw;
    private Double oddsBwAway;
    private Instant oddsUpdatedAt;

    protected Fixture() {
    }

    public Double getOddsBwHome() { return oddsBwHome; }
    public Double getOddsBwDraw() { return oddsBwDraw; }
    public Double getOddsBwAway() { return oddsBwAway; }
    public Instant getOddsUpdatedAt() { return oddsUpdatedAt; }

    public boolean hasBetwayOdds() {
        return oddsBwHome != null && oddsBwDraw != null && oddsBwAway != null;
    }

    public void setBetwayOdds(double home, double draw, double away, Instant at) {
        this.oddsBwHome = home;
        this.oddsBwDraw = draw;
        this.oddsBwAway = away;
        this.oddsUpdatedAt = at;
    }

    public Fixture(String leagueCode, Instant kickoff, String homeTeam, String awayTeam) {
        this.leagueCode = leagueCode;
        this.kickoff = kickoff;
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
    }

    public Long getId() { return id; }
    public String getLeagueCode() { return leagueCode; }
    public Instant getKickoff() { return kickoff; }
    public String getHomeTeam() { return homeTeam; }
    public String getAwayTeam() { return awayTeam; }
    public Enums.FixtureStatus getStatus() { return status; }
    public void setStatus(Enums.FixtureStatus status) { this.status = status; }
    public Integer getHomeGoals() { return homeGoals; }
    public void setHomeGoals(Integer homeGoals) { this.homeGoals = homeGoals; }
    public Integer getAwayGoals() { return awayGoals; }
    public void setAwayGoals(Integer awayGoals) { this.awayGoals = awayGoals; }
    public Double getProbHome() { return probHome; }
    public Double getProbDraw() { return probDraw; }
    public Double getProbAway() { return probAway; }
    public Instant getPredictedAt() { return predictedAt; }

    public void snapshot(double home, double draw, double away, Instant at) {
        this.probHome = home;
        this.probDraw = draw;
        this.probAway = away;
        this.predictedAt = at;
    }
}
