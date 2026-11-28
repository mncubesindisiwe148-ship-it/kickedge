package com.kickedge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** A bet the user logs in their journal. KickEdge never places bets. */
@Entity
@Table(name = "bet")
public class Bet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    private String leagueCode;
    private String homeTeam;
    private String awayTeam;

    @Column(nullable = false)
    private String marketKey;

    @Column(nullable = false)
    private String selectionLabel;

    @Column(nullable = false)
    private String bookmaker;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal odds;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal stake;

    private Double modelProbability;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Enums.BetStatus status = Enums.BetStatus.OPEN;

    @Column(precision = 10, scale = 3)
    private BigDecimal closingOdds;

    @Column(nullable = false)
    private Instant placedAt;

    private Instant settledAt;
    private String note;

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getLeagueCode() { return leagueCode; }
    public void setLeagueCode(String leagueCode) { this.leagueCode = leagueCode; }
    public String getHomeTeam() { return homeTeam; }
    public void setHomeTeam(String homeTeam) { this.homeTeam = homeTeam; }
    public String getAwayTeam() { return awayTeam; }
    public void setAwayTeam(String awayTeam) { this.awayTeam = awayTeam; }
    public String getMarketKey() { return marketKey; }
    public void setMarketKey(String marketKey) { this.marketKey = marketKey; }
    public String getSelectionLabel() { return selectionLabel; }
    public void setSelectionLabel(String selectionLabel) { this.selectionLabel = selectionLabel; }
    public String getBookmaker() { return bookmaker; }
    public void setBookmaker(String bookmaker) { this.bookmaker = bookmaker; }
    public BigDecimal getOdds() { return odds; }
    public void setOdds(BigDecimal odds) { this.odds = odds; }
    public BigDecimal getStake() { return stake; }
    public void setStake(BigDecimal stake) { this.stake = stake; }
    public Double getModelProbability() { return modelProbability; }
    public void setModelProbability(Double modelProbability) { this.modelProbability = modelProbability; }
    public Enums.BetStatus getStatus() { return status; }
    public void setStatus(Enums.BetStatus status) { this.status = status; }
    public BigDecimal getClosingOdds() { return closingOdds; }
    public void setClosingOdds(BigDecimal closingOdds) { this.closingOdds = closingOdds; }
    public Instant getPlacedAt() { return placedAt; }
    public void setPlacedAt(Instant placedAt) { this.placedAt = placedAt; }
    public Instant getSettledAt() { return settledAt; }
    public void setSettledAt(Instant settledAt) { this.settledAt = settledAt; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
