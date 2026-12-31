package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.chat.ChatLogic;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Names of the homes read in the server messages, without anything from the game. */
public final class HomeLogic {
    private HomeLogic() {}

    /** What a message teaches: the home exists, or no longer exists. */
    public record Change(String name, boolean exists) {}

    /** Always at the start of the line: a player who copies the sentence in the chat has their name in front. */
    private static final Pattern LIST = Pattern.compile("^Homes \\((\\d{1,4})/\\d+\\):?(.*)$", Pattern.DOTALL),
            STATE = Pattern.compile("^Home '([^']+)' (.+)$"),
            TRAVEL = Pattern.compile("^(?:Teleporting to|Teleported to|Sending you to) home '([^']+)'.*$");

    private static final Pattern VALID = Pattern.compile("[^\\s'§/]+"), HOME = Pattern.compile("/?homes?(?:\\s.*)?"),
            CHANGES = Pattern.compile("/?(?:sethome|delhome)(?:\\s.*)?"), LISTS = Pattern.compile("(?i)/?homes");

    /** In a dungeon, the server refuses all commands. The exact start of the line: a player cannot imitate it. */
    public static boolean refused(String line) {
        return ChatLogic.plain(line).trim().startsWith("[Dungeon] Commands are disabled inside the dungeon.");
    }

    public static boolean valid(String name) {
        return name != null && name.length() <= 40 && VALID.matcher(name).matches();
    }

    /** Shortcut that may open the list: /home, /homes, or /home followed by a name, which still goes there when released in the wheel. */
    public static boolean isHome(String command) {
        return HOME.matcher(command.trim().toLowerCase(Locale.ROOT)).matches();
    }

    /** Command that adds or removes a home. */
    public static boolean changes(String command) {
        return CHANGES.matcher(command.trim().toLowerCase(Locale.ROOT)).matches();
    }

    public static boolean lists(String command) {
        return LISTS.matcher(command.trim()).matches();
    }

    /** Answer to /homes, in the server's order. null when the line is not one, or when it is incomplete. */
    public static List<String> names(String line) {
        Matcher matcher = LIST.matcher(line.trim());
        if (!matcher.matches()) return null;
        int count = Integer.parseInt(matcher.group(1));
        List<String> names = new ArrayList<>();
        for (String part : matcher.group(2).split(",")) {
            // The last name is followed by a sentence: "tt  Tap a name to go there, ...".
            String name = part.trim().split("\\s", 2)[0];
            if (names.size() < count && valid(name)) names.add(name);
        }
        return names.size() == count ? names : null;
    }

    /** null when the message is not about a home of the player. */
    public static Change read(String line) {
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
