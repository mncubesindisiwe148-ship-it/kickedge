package com.kickedge.engine;

import java.util.List;
import java.util.Locale;

/**
 * Canonical market identifiers shared by the API, the journal and the UI.
 *
 * <pre>
 * 1X2_HOME | 1X2_DRAW | 1X2_AWAY
 * DC_1X | DC_X2 | DC_12
 * DNB_HOME | DNB_AWAY              (draw no bet - draw refunds the stake)
 * BTTS_YES | BTTS_NO
 * OU_{line}_OVER | OU_{line}_UNDER (line is x.5, e.g. OU_2.5_OVER)
 * </pre>
 */
public final class MarketKey {

    /** win / push (stake returned) probabilities; the rest is a loss. */
    public record Outcome(double win, double push) {
        public double lose() {
            return Math.max(0.0, 1.0 - win - push);
        }
    }

    private MarketKey() {
    }

    public static Outcome outcome(ScoreGrid g, String key) {
        String k = key == null ? "" : key.trim().toUpperCase(Locale.ROOT);
        switch (k) {
            case "1X2_HOME":
                return new Outcome(g.homeWin(), 0);
            case "1X2_DRAW":
                return new Outcome(g.draw(), 0);
            case "1X2_AWAY":
                return new Outcome(g.awayWin(), 0);
            case "DC_1X":
                return new Outcome(g.homeWin() + g.draw(), 0);
            case "DC_X2":
                return new Outcome(g.awayWin() + g.draw(), 0);
            case "DC_12":
                return new Outcome(g.homeWin() + g.awayWin(), 0);
            case "DNB_HOME":
                return new Outcome(g.homeWin(), g.draw());
            case "DNB_AWAY":
                return new Outcome(g.awayWin(), g.draw());
            case "BTTS_YES":
                return new Outcome(g.btts(), 0);
            case "BTTS_NO":
                return new Outcome(1.0 - g.btts(), 0);
            default:
                break;
        }
        if (k.startsWith("OU_")) {
            String[] parts = k.split("_");
            if (parts.length == 3) {
                double line = parseLine(parts[1]);
                double over = g.totalOver(line);
                if (parts[2].equals("OVER")) {
                    return new Outcome(over, 0);
                }
                if (parts[2].equals("UNDER")) {
                    return new Outcome(1.0 - over, 0);
                }
            }
        }
        throw new IllegalArgumentException("Unknown market key: " + key);
    }

    private static double parseLine(String s) {
        double line;
        try {
            line = Double.parseDouble(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad over/under line: " + s);
        }
        boolean half = Math.abs((line * 2) - Math.rint(line * 2)) < 1e-9 && ((long) Math.rint(line * 2)) % 2 == 1;
        if (!half || line < 0.5 || line > 6.5) {
            throw new IllegalArgumentException("Over/under line must be x.5 between 0.5 and 6.5");
        }
        return line;
    }

    public static boolean isValid(String key) {
        try {
            outcome(ScoreGridHolder.PROBE, key);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Market group, e.g. 1X2, OU_2.5, BTTS, DNB or DC. */
    public static String group(String key) {
        String k = key.trim().toUpperCase(Locale.ROOT);
        if (k.startsWith("OU_")) {
            String[] parts = k.split("_");
            return "OU_" + parts[1];
        }
        int i = k.indexOf('_');
        return i < 0 ? k : k.substring(0, i);
    }

    /**
     * Members of a group that together cover every outcome, so their prices
     * contain the bookmaker margin. Empty for non-exclusive groups (DC).
     */
    public static List<String> groupMembers(String group) {
        if (group.equals("1X2")) {
            return List.of("1X2_HOME", "1X2_DRAW", "1X2_AWAY");
        }
        if (group.equals("BTTS")) {
            return List.of("BTTS_YES", "BTTS_NO");
        }
        if (group.equals("DNB")) {
            return List.of("DNB_HOME", "DNB_AWAY");
        }
        if (group.startsWith("OU_")) {
            return List.of(group + "_OVER", group + "_UNDER");
        }
        return List.of();
    }

    public static String groupLabel(String group) {
        if (group.equals("1X2")) {
            return "Match result (1X2)";
        }
        if (group.equals("BTTS")) {
            return "Both teams to score";
        }
        if (group.equals("DNB")) {
            return "Draw no bet";
        }
        if (group.equals("DC")) {
            return "Double chance";
        }
        if (group.startsWith("OU_")) {
            return "Total goals " + group.substring(3);
        }
        return group;
    }

    public static String label(String key, String home, String away) {
        String k = key.trim().toUpperCase(Locale.ROOT);
        switch (k) {
            case "1X2_HOME":
                return home + " to win";
            case "1X2_DRAW":
                return "Draw";
            case "1X2_AWAY":
                return away + " to win";
            case "DC_1X":
                return home + " or draw";
            case "DC_X2":
                return away + " or draw";
            case "DC_12":
                return "Either team wins (no draw)";
            case "DNB_HOME":
                return home + " (draw no bet)";
            case "DNB_AWAY":
                return away + " (draw no bet)";
            case "BTTS_YES":
                return "Both teams to score";
            case "BTTS_NO":
                return "Both teams NOT to score";
            default:
                break;
        }
        if (k.startsWith("OU_")) {
            String[] parts = k.split("_");
            return (parts[2].equals("OVER") ? "Over " : "Under ") + parts[1] + " goals";
        }
        return key;
    }

    /** Lazily built grid used only to validate keys. */
    private static final class ScoreGridHolder {
        static final ScoreGrid PROBE = ScoreGrid.build(1.4, 1.1, -0.05, 8);
    }
}
