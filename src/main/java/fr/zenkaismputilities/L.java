package fr.zenkaismputilities;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Langue du mod, indépendante de celle du jeu. L'anglais et le français sont dans le code ;
 * l'espagnol et le portugais du Brésil sont dans i18n.tsv, rangés par texte anglais.
 */
public final class L {
    private L() {}

    public static final String[] CODES = {"en", "fr", "es", "pt"};
    public static final String[] NAMES = {"English", "Français", "Español", "Português (BR)"};

    private static final Map<String, String[]> TABLE = load();

    public static int index() {
        String language = Settings.get().language;
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(language)) return i;
        return 0;
    }

    /** Vrai le temps de relever les noms anglais des réglages, qui servent d'identifiants aux favoris. */
    static boolean english;

    public static String t(String english, String french) {
        int i = L.english ? 0 : index();
        if (i == 0) return english;
        if (i == 1) return french;
        String[] found = TABLE.get(english);
        return found == null ? english : found[i - 2];
    }

    private static Map<String, String[]> load() {
        Map<String, String[]> table = new HashMap<>();
        try (InputStream in = L.class.getResourceAsStream("/assets/zenkaismp_utilities/i18n.tsv");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] part = line.split("\t", -1);
                if (part.length == 3) table.put(part[0], new String[]{part[1], part[2]});
            }
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Translations unavailable, using English", e);
        }
        return table;
    }
}
