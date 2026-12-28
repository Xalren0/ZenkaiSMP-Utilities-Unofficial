package fr.zenkaismputilities;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : recherche d'un réglage, sans tenir compte des accents ni des majuscules. */
final class SearchLogic {
    private SearchLogic() {}

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    static String plain(String text) {
        return fold(text).replace('\u2019', '\'').trim();
    }

    /** Sans majuscule ni accent : « épée » se trouve aussi dans « EPEE ». */
    static String fold(String text) {
        return ACCENTS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    /** 0 : rien. 1 : dans la description. 2 : dans le nom. 3 : le nom commence par la recherche. Chaque mot doit s'y trouver. */
    static int score(String search, String name, String details) {
        String wanted = plain(search), label = plain(name);
        if (wanted.isEmpty()) return 0;
        if (label.startsWith(wanted)) return 3;
        String all = label + ' ' + plain(details);
        boolean inName = true;
        for (String word : wanted.split("\\s+")) {
            if (!all.contains(word)) return 0;
            inName &= label.contains(word);
        }
        return inName ? 2 : 1;
    }
}
