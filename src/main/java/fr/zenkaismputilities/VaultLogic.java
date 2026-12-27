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
