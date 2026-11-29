package com.kickedge.engine;

import java.util.Locale;

/** Works out whether a bet on a given market won, lost or was refunded, from the final score. */
public final class BetGrader {

    public enum Result { WON, LOST, VOID }

    private BetGrader() {
    }

    /** The result of a bet on this market for a full-time score, or null if the market key is not recognised. */
    public static Result grade(String marketKey, int homeGoals, int awayGoals) {
        if (marketKey == null) {
            return null;
        }
        String k = marketKey.trim().toUpperCase(Locale.ROOT);
        int total = homeGoals + awayGoals;
        if (k.startsWith("OU_")) {
            String[] parts = k.split("_");
            if (parts.length != 3) {
                return null;
            }
            double line;
            try {
                line = Double.parseDouble(parts[1]);
            } catch (NumberFormatException e) {
                return null;
            }
            if (total == line) {
                return Result.VOID; // not possible on x.5 lines; refund if a whole-number line ever appears
            }
            boolean over = total > line;
            if (parts[2].equals("OVER")) {
                return over ? Result.WON : Result.LOST;
            }
            if (parts[2].equals("UNDER")) {
                return over ? Result.LOST : Result.WON;
            }
            return null;
        }
        return switch (k) {
            case "1X2_HOME" -> win(homeGoals > awayGoals);
            case "1X2_DRAW" -> win(homeGoals == awayGoals);
            case "1X2_AWAY" -> win(awayGoals > homeGoals);
            case "DC_1X" -> win(homeGoals >= awayGoals);
            case "DC_X2" -> win(awayGoals >= homeGoals);
            case "DC_12" -> win(homeGoals != awayGoals);
            case "DNB_HOME" -> homeGoals == awayGoals ? Result.VOID : win(homeGoals > awayGoals);
            case "DNB_AWAY" -> homeGoals == awayGoals ? Result.VOID : win(awayGoals > homeGoals);
            case "BTTS_YES" -> win(homeGoals > 0 && awayGoals > 0);
            case "BTTS_NO" -> win(homeGoals == 0 || awayGoals == 0);
            default -> null;
        };
    }

    private static Result win(boolean won) {
        return won ? Result.WON : Result.LOST;
    }
}