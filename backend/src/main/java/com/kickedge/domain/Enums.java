package com.kickedge.domain;

/** Namespace for the small enums used across the domain. */
public final class Enums {

    private Enums() {
    }

    public enum Role { USER, ADMIN }

    public enum Plan { FREE, PRO }

    public enum FixtureStatus { SCHEDULED, FINISHED, POSTPONED }

    public enum BetStatus { OPEN, WON, LOST, VOID }

    public enum LimitPeriod { DAILY, WEEKLY, MONTHLY }
}
