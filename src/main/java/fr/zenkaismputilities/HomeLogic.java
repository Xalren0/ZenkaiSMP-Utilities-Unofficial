package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Noms des homes lus dans les messages du serveur, sans rien du jeu. */
final class HomeLogic {
    private HomeLogic() {}

    /** Ce qu'un message apprend : le home existe, ou n'existe plus. */
    record Change(String name, boolean exists) {}

    /** Toujours en début de ligne : un joueur qui recopie la phrase dans le chat a son pseudo devant. */
    private static final Pattern LIST = Pattern.compile("^Homes \\((\\d{1,4})/\\d+\\):?(.*)$", Pattern.DOTALL), STATE = Pattern.compile("^Home '([^']+)' (.+)$"),
            TRAVEL = Pattern.compile("^(?:Teleporting to|Teleported to|Sending you to) home '([^']+)'.*$");

    private static final Pattern VALID = Pattern.compile("[^\\s'§/]+"), HOME = Pattern.compile("/?homes?(?:\\s.*)?"),
            CHANGES = Pattern.compile("/?(?:sethome|delhome)(?:\\s.*)?"), LISTS = Pattern.compile("(?i)/?homes");

    /** Dans un donjon, le serveur refuse toutes les commandes. Le début de ligne exact : un joueur ne peut pas l'imiter. */
    static boolean refused(String line) {
        return ChatLogic.plain(line).trim().startsWith("[Dungeon] Commands are disabled inside the dungeon.");
    }

    static boolean valid(String name) {
        return name != null && name.length() <= 40 && VALID.matcher(name).matches();
    }

    /** Raccourci qui peut ouvrir la liste : /home, /homes, ou /home suivi d'un nom, qui y va toujours si on relâche dans la roue. */
    static boolean isHome(String command) {
        return HOME.matcher(command.trim().toLowerCase(Locale.ROOT)).matches();
    }

    /** Commande qui ajoute ou retire un home. */
    static boolean changes(String command) {
        return CHANGES.matcher(command.trim().toLowerCase(Locale.ROOT)).matches();
    }

    static boolean lists(String command) {
        return LISTS.matcher(command.trim()).matches();
    }

    /** Réponse de /homes, dans l'ordre du serveur. null si la ligne n'en est pas une, ou si elle est incomplète. */
    static List<String> names(String line) {
        Matcher matcher = LIST.matcher(line.trim());
        if (!matcher.matches()) return null;
        int count = Integer.parseInt(matcher.group(1));
        List<String> names = new ArrayList<>();
        for (String part : matcher.group(2).split(",")) {
            // Le dernier nom est suivi d'une phrase : "tt  Tap a name to go there, ...".
            String name = part.trim().split("\\s", 2)[0];
            if (names.size() < count && valid(name)) names.add(name);
        }
        return names.size() == count ? names : null;
    }

    /** null si le message ne parle pas d'un home du joueur. */
    static Change read(String line) {
        String text = line.trim();
        Matcher travel = TRAVEL.matcher(text);
        if (travel.matches()) return change(travel.group(1), true);
        Matcher state = STATE.matcher(text);
        if (!state.matches()) return null;
        String what = state.group(2).toLowerCase(Locale.ROOT);
        if (what.contains("not found") || what.contains("delet") || what.contains("remov")) return change(state.group(1), false);
        return what.contains("set") || what.contains("updated") || what.contains("moved") ? change(state.group(1), true) : null;
    }

    private static Change change(String name, boolean exists) {
        return valid(name) ? new Change(name, exists) : null;
    }
}
