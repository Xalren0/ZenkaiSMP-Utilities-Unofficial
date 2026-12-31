package fr.zenkaismputilities.menu;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: search for a setting, ignoring accents and capitals. */
public final class SearchLogic {
    private SearchLogic() {}

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    static String plain(String text) {
        return fold(text).replace('\u2019', '\'').trim();
    }

    /** Without capitals or accents: "épée" is also found in "EPEE". */
    public static String fold(String text) {
        return ACCENTS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    /** 0: nothing. 1: in the description. 2: in the name. 3: the name starts with the search. Each word must be found there. */
    public static int score(String search, String name, String details) {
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
