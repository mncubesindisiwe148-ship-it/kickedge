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

/**
 * A self-set staking limit for one period. Tightening applies immediately;
 * loosening or removing waits for a cooling period (pending_*).
 */
@Entity
@Table(name = "stake_limit")
public class StakeLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Enums.LimitPeriod period;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(precision = 12, scale = 2)
    private BigDecimal pendingAmount;

    @Column(nullable = false)
    private boolean pendingRemoval;

    private Instant pendingFrom;

    protected StakeLimit() {
    }

    public StakeLimit(Long userId, Enums.LimitPeriod period) {
        this.userId = userId;
        this.period = period;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Enums.LimitPeriod getPeriod() { return period; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getPendingAmount() { return pendingAmount; }
    public boolean isPendingRemoval() { return pendingRemoval; }
    public Instant getPendingFrom() { return pendingFrom; }

    public void schedule(BigDecimal newAmount, boolean removal, Instant effectiveAt) {
        this.pendingAmount = newAmount;
        this.pendingRemoval = removal;
        this.pendingFrom = effectiveAt;
    }

    public void clearPending() {
        this.pendingAmount = null;
        this.pendingRemoval = false;
        this.pendingFrom = null;
    }

    /** Promotes a due pending change to the live limit. Returns true if anything changed. */
    public boolean applyPending(Instant now) {
        if (pendingFrom == null || pendingFrom.isAfter(now)) {
            return false;
        }
        this.amount = pendingRemoval ? null : pendingAmount;
        clearPending();
        return true;
    }
}
