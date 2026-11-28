package com.kickedge.service;

import com.kickedge.web.Dto;
import java.util.List;

/**
 * Single source of truth for responsible-gambling copy. VERIFY every phone
 * number and URL against the regulator's current publications before launch.
 */
public final class Compliance {

    private Compliance() {
    }

    public static final List<String> BOOKMAKERS = List.of("Betway", "Hollywoodbets", "Other");

    public static final String DISCLAIMER =
            "KickEdge produces statistical estimates, not tips or guarantees. Bookmakers price in a margin, "
                    + "so most people lose money betting over time. Never stake money you cannot afford to lose. "
                    + "18+ only. KickEdge is independent and not affiliated with, endorsed by or connected to "
                    + "Betway or Hollywoodbets, and it cannot place bets for you.";

    public static final List<Dto.Helpline> HELPLINES = List.of(
            new Dto.Helpline("National Responsible Gambling Programme (South Africa)", "0800 006 008",
                    "https://www.responsiblegambling.org.za",
                    "Free, confidential counselling. Check the number on the website before relying on it."),
            new Dto.Helpline("Gamblers Anonymous South Africa", null,
                    "https://www.gamblersanonymous.org.za",
                    "Peer support meetings."));

    public static final String SAFE_PLAY_NOTE =
            "Limits here apply to the stakes you log in KickEdge and are a tracking aid. "
                    + "Also set deposit and loss limits (or self-exclude) directly with your bookmaker.";
}
