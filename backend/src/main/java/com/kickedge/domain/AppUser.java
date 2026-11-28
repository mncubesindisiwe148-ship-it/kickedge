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
import java.time.LocalDate;

@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Enums.Role role = Enums.Role.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Enums.Plan plan = Enums.Plan.FREE;

    @Column(nullable = false)
    private Instant adultConfirmedAt;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant coolingOffUntil;
    private Instant selfExcludedUntil;
    private LocalDate usageDate;

    @Column(nullable = false)
    private int usageCount;

    @Column(nullable = false)
    private boolean enabled = true;

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public Enums.Role getRole() { return role; }
    public void setRole(Enums.Role role) { this.role = role; }
    public Enums.Plan getPlan() { return plan; }
    public void setPlan(Enums.Plan plan) { this.plan = plan; }
    public Instant getAdultConfirmedAt() { return adultConfirmedAt; }
    public void setAdultConfirmedAt(Instant adultConfirmedAt) { this.adultConfirmedAt = adultConfirmedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getCoolingOffUntil() { return coolingOffUntil; }
    public void setCoolingOffUntil(Instant coolingOffUntil) { this.coolingOffUntil = coolingOffUntil; }
    public Instant getSelfExcludedUntil() { return selfExcludedUntil; }
    public void setSelfExcludedUntil(Instant selfExcludedUntil) { this.selfExcludedUntil = selfExcludedUntil; }
    public LocalDate getUsageDate() { return usageDate; }
    public void setUsageDate(LocalDate usageDate) { this.usageDate = usageDate; }
    public int getUsageCount() { return usageCount; }
    public void setUsageCount(int usageCount) { this.usageCount = usageCount; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
