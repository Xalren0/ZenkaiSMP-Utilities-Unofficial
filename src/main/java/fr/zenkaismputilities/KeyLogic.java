package fr.zenkaismputilities;

import java.util.Locale;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lettres des touches demandées par le serveur, sans Minecraft pour rester testable. */
public final class KeyLogic {
    private KeyLogic() {}

    private static final Pattern PAIR = Pattern.compile("\\bA(/| and | et | y | e )D\\b");
    private static final Pattern MOVES = Pattern.compile("\\bWASD\\b");

    /** choice : -1 tant que le joueur n'a rien choisi. Le français du mod ne distingue pas le Canada : c'est la langue du jeu qui le dit. */
    static boolean on(int choice, String mod, String game) {
        if (choice >= 0) return choice == 1;
        return "fr_fr".equals(game) || "fr".equals(mod) && !"fr_ca".equals(game);
    }

    /** Lettre QWERTY remplacée par celle de la même place. Espace, flèches et chiffres ne changent pas. */
    static String letter(String asked, IntFunction<String> real) {
        if (asked == null) return null;
        String key = asked.trim().toUpperCase(Locale.ROOT);
        if (key.length() != 1 || key.charAt(0) < 'A' || key.charAt(0) > 'Z') return asked;
        String name = real.apply(key.charAt(0));
        return name == null || name.isBlank() ? asked : name.toUpperCase(Locale.ROOT);
    }

    /** Consignes des mini-jeux : « WASD », « A/D », « A and D ». */
    static String sentence(String text, IntFunction<String> real) {
        if (text == null || text.indexOf('D') < 0) return text;
        String out = text;
        if (out.contains("WASD"))
            out = MOVES.matcher(out).replaceAll(Matcher.quoteReplacement(letter("W", real) + letter("A", real) + letter("S", real) + letter("D", real)));
        Matcher pair = PAIR.matcher(out);
        return pair.find() ? pair.replaceAll(Matcher.quoteReplacement(letter("A", real)) + "$1" + Matcher.quoteReplacement(letter("D", real))) : out;
    }
}
