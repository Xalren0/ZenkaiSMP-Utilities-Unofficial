package fr.zenkaismputilities.core;

import java.util.Locale;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Letters of the keys requested by the server, without Minecraft so that it stays testable. */
public final class KeyLogic {
    private KeyLogic() {}

    private static final Pattern PAIR = Pattern.compile("\\bA(/| and | et | y | e )D\\b");
    private static final Pattern MOVES = Pattern.compile("\\bWASD\\b");

    /** choice: -1 as long as the player chose nothing. The mod's French does not tell Canada apart: the game language does. */
    static boolean on(int choice, String mod, String game) {
        if (choice >= 0) return choice == 1;
        return "fr_fr".equals(game) || "fr".equals(mod) && !"fr_ca".equals(game);
    }

    /** QWERTY letter replaced by the one at the same place. Space, arrows and digits do not change. */
    static String letter(String asked, IntFunction<String> real) {
        if (asked == null) return null;
        String key = asked.trim().toUpperCase(Locale.ROOT);
        if (key.length() != 1 || key.charAt(0) < 'A' || key.charAt(0) > 'Z') return asked;
        String name = real.apply(key.charAt(0));
        return name == null || name.isBlank() ? asked : name.toUpperCase(Locale.ROOT);
    }

    /** Instructions of the mini-games: "WASD", "A/D", "A and D". */
    static String sentence(String text, IntFunction<String> real) {
        if (text == null || text.indexOf('D') < 0) return text;
        String out = text;
        if (out.contains("WASD"))
            out = MOVES.matcher(out).replaceAll(Matcher.quoteReplacement(letter("W", real) + letter("A", real)
            + letter("S", real) + letter("D", real)));
        Matcher pair = PAIR.matcher(out);
        return pair.find() ? pair.replaceAll(Matcher.quoteReplacement(letter("A", real)) + "$1"
                + Matcher.quoteReplacement(letter("D", real))) : out;
    }
}
