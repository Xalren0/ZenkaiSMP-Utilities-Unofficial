package fr.zenkaismputilities;

import java.util.Locale;
import java.util.regex.Pattern;

/** Reconnaître le menu des vaults et les coffres ouverts depuis lui, sans rien du jeu. */
final class VaultLogic {
    private VaultLogic() {}

    /** Temps maximum entre le clic dans le menu et l'ouverture du coffre. */
    static final long CLICK_MS = 3000;

    private static final Pattern NUMBERED = Pattern.compile("vault\\s*#\\s*\\d+");

    private static String clean(String title) {
        return title == null ? "" : ChatLogic.plain(title).trim().toLowerCase(Locale.ROOT);
    }

    static boolean isMenu(String title) {
        return clean(title).equals("personal vaults");
    }

    private static final Pattern NUMBER = Pattern.compile("vault\\s*#?\\s*(\\d{1,3})\\b");

    /** Un vault ouvert, par son titre seul. */
    static boolean numbered(String title) {
        return NUMBERED.matcher(clean(title)).find();
    }

    /** Numéro du vault écrit sur un objet du menu, ou 0. */
    static int number(String name) {
        java.util.regex.Matcher found = NUMBER.matcher(clean(name));
        return found.find() ? Integer.parseInt(found.group(1)) : 0;
    }

    /** Vault que le joueur n'a pas encore. */
    static boolean locked(String text) {
        String line = clean(text);
        return line.contains("locked") && !line.contains("unlocked") || line.contains("not unlocked") || line.contains("store.") || line.contains("click to buy");
    }

    /** Attente avant un nouvel essai, en millisecondes : rien après un succès, puis de 30 secondes à 10 minutes. */
    static long retry(int failures) {
        return failures <= 0 ? 0 : Math.min(600_000, 30_000L << Math.min(5, failures - 1));
    }

    /**
     * La fenêtre de coffre qui s'ouvre est-elle un vault ?
     *
     * @param fromVault elle remplace un vault déjà ouvert (autre page, rafraîchissement)
     * @param sinceClick millisecondes depuis le dernier clic dans le menu des vaults
     */
    static boolean isVault(String title, boolean fromVault, long sinceClick) {
        if (isMenu(title)) return false;
        return fromVault || NUMBERED.matcher(clean(title)).find() || sinceClick >= 0 && sinceClick <= CLICK_MS;
    }
}
