package com.kickedge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "match_result")
public class MatchResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String leagueCode;

    @Column(nullable = false)
    private LocalDate matchDate;

    @Column(nullable = false)
    private String homeTeam;

    @Column(nullable = false)
    private String awayTeam;

    @Column(nullable = false)
    private int homeGoals;

    @Column(nullable = false)
    private int awayGoals;

    protected MatchResult() {
    }

    public MatchResult(String leagueCode, LocalDate matchDate, String homeTeam, String awayTeam,
                       int homeGoals, int awayGoals) {
        this.leagueCode = leagueCode;
        this.matchDate = matchDate;
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.homeGoals = homeGoals;
        this.awayGoals = awayGoals;
    }

    public Long getId() { return id; }
    public String getLeagueCode() { return leagueCode; }
    public LocalDate getMatchDate() { return matchDate; }
    public String getHomeTeam() { return homeTeam; }
    public String getAwayTeam() { return awayTeam; }
    public int getHomeGoals() { return homeGoals; }
    public int getAwayGoals() { return awayGoals; }
}
