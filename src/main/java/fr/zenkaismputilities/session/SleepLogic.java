package fr.zenkaismputilities.session;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decisions of the sleep mode (SleepMode), without anything from the game. */
public final class SleepLogic {
    private SleepLogic() {}

    /** A real frame from time to time: the game and the mods then empty what they keep for drawing. */
    static final long REAL = 30_000;
    static final long SETTLE = 5_000, CLEAN = 300_000;
    private static final Pattern WORTH = Pattern.compile("(\\d[\\d.,]*)\\s*([KMBT]?)\\s*TP\\b");

    /** Cores left to the game: all but those with the most cache. 0: change nothing. */
    static long others(long all, long fast) {
        long rest = all & ~fast;
        return fast == 0 || Long.bitCount(rest) < 4 ? 0 : rest;
    }

    /** TP of one orb, read in a line of its description; 0 when the line gives none. */
    static double worth(String line) {
        Matcher found = WORTH.matcher(line);
        if (!found.find()) return 0;
        String number = found.group(1).replaceAll("[.,]+$", "");
        // "1,500" or "1.500.000": groups of three are thousands, anything else is a decimal.
        boolean thousands = number.matches("\\d{1,3}([.,]\\d{3})+") && found.group(2).isEmpty();
        double value = Double.parseDouble(thousands ? number.replaceAll("[.,]", "") : decimal(number));
        return value * Math.pow(1000, " KMBT".indexOf(found.group(2).isEmpty() ? " " : found.group(2)));
    }

    private static String decimal(String number) {
        int last = Math.max(number.lastIndexOf('.'), number.lastIndexOf(','));
        return last < 0 ? number : number.substring(0, last).replaceAll("[.,]", "") + "." + number.substring(last + 1);
    }

    /** "45 s", "12 min", "3 h 05". */
    static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return s < 60 ? s + " s" : s < 3600 ? s / 60 + " min" : "%d h %02d".formatted(s / 3600, s / 60 % 60);
    }
}
