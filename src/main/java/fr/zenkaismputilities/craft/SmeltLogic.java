package fr.zenkaismputilities.craft;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Choice of the stacks to smelt and reading of the server answers, without anything from the game. */
public final class SmeltLogic {
    private SmeltLogic() {}

    private static final Pattern WAIT = Pattern.compile("^Wait (\\d{1,3})s before using this again");

    /**
     * Stack to smelt entirely: the largest one that does not exceed the wanted quantity, hotbar first when equal.
     * @param counts quantity per slot, 0 when it is not the item
     * @return the slot, or -1 when a stack must be split
     */
    public static int whole(int[] counts, int wanted) {
        int best = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > 0 && counts[i] <= wanted && (best < 0 || counts[i] > counts[best])) best = i;
        }
        return best;
    }

    /** The smallest stack larger than the wanted quantity, or -1. */
    public static int larger(int[] counts, int wanted) {
        int best = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > wanted && (best < 0 || counts[i] < counts[best])) best = i;
        }
        return best;
    }

    /** Seconds to wait when the server asks for it, 0 otherwise. */
    public static int wait(String line) {
        Matcher m = WAIT.matcher(line.trim());
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** Server line that may explain a refusal of /smelt. */
    static boolean about(String line) {
        String text = line.toLowerCase(Locale.ROOT);
        return text.contains("smelt") || text.contains("permission") || text.contains("unknown command");
    }

    /** Quantity written by the player, from 0 to max; -1 when it is not a number. */
    public static int amount(String text, int max) {
        String digits = text.trim();
        return digits.matches("\\d{1,6}") ? Math.min(max, Integer.parseInt(digits)) : -1;
    }
}
