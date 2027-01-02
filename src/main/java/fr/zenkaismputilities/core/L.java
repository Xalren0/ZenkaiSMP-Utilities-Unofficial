package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import net.minecraft.client.Minecraft;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Language of the mod, independent of the game's. The code holds the English texts; i18n.tsv gives the French, Spanish and Brazilian
 * Portuguese ones, indexed by English text.
 */
public final class L {
    private L() {}

    public static final String[] CODES = {"en", "fr", "es", "pt"};
    public static final String[] NAMES = {"English", "Français", "Español", "Português (BR)"};

    private static final Map<String, String[]> TABLE = load();

    public static int index() {
        if (english) return 0;
        String language = ofGame ? Minecraft.getInstance().options.languageCode : Settings.get().general.language;
        if (ofGame && language.length() > 2) language = language.substring(0, 2);
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(language)) return i;
        return 0;
    }

    private static boolean english, ofGame;

    /** The texts built by this work, in the language of Minecraft and not in the one chosen for the mod. */
    public static <T> T game(Supplier<T> work) {
        ofGame = true;
        try {
            return work.get();
        } finally {
            ofGame = false;
        }
    }

    /** The texts built by this work, in English: the names of the settings identify the favourites, whatever the language. */
    public static <T> T english(Supplier<T> work) {
        english = true;
        try {
            return work.get();
        } finally {
            english = false;
        }
    }

    /** This English text in the language of the player; the English one when it has no translation. */
    public static String t(String english) {
        int i = index();
        if (i == 0) return english;
        String[] found = TABLE.get(english);
        return found == null ? english : found[i - 1];
    }

    private static Map<String, String[]> load() {
        Map<String, String[]> table = new HashMap<>();
        try (InputStream in = L.class.getResourceAsStream("/assets/zenkaismp_utilities/i18n.tsv");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] part = line.split("\t", -1);
                if (part.length == CODES.length) table.put(part[0], new String[]{part[1], part[2], part[3]});
            }
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Translations unavailable, using English", e);
        }
        return table;
    }
}
