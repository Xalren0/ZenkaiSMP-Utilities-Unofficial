package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.Settings;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: dungeon chat lines, party members, and game to join. */
public final class DungeonLogic {
    private DungeonLogic() {}

    private static final Pattern OPENED = Pattern.compile("^\\[Dungeon\\] ([.\\w]{2,16}) opened the ");
    private static final Pattern PAID = Pattern.compile("^\\[Dungeon\\] You received \\$[\\d,.]+ for completing the dungeon!");
    private static final Pattern PARTY = Pattern.compile("^\\[DMZ-Party\\] ([.\\w]{2,16}) (joined|left) the party!?$");
    private static final Pattern PARTY_OVER = Pattern.compile("^\\[DMZ-Party\\] You (?:joined|left|disbanded) the party!?$");

    private static String clean(String line) {
        return ChatLogic.plain(line).trim();
    }

    /** Player who has just opened a dungeon, or null. */
    static String opener(String line) {
        Matcher m = OPENED.matcher(clean(line));
        return m.find() ? m.group(1) : null;
    }

    /** NONE, then WON: victory, items are already given; PAID: the money too, nothing more is expected. */
    enum End { NONE, WON, PAID }

    static End end(String line) {
        String text = clean(line);
        if (!text.startsWith("[Dungeon] ")) return End.NONE;
        if (PAID.matcher(text).find()) return End.PAID;
        return text.startsWith("[Dungeon] Teleporting out in ") ? End.WON : End.NONE;
    }

    static boolean left(String line) {
        return clean(line).startsWith("[Dungeon] You left the dungeon");
    }

    public static boolean enteredRift(String line) {
        return clean(line).startsWith("[Rift] You stepped into the ");
    }

    /** exists: this player joined the party, or left it. name null: the player's party has changed, forget everything. */
    record Party(String name, boolean exists) {}

    static Party party(String line) {
        String text = clean(line);
        if (PARTY_OVER.matcher(text).matches()) return new Party(null, false);
        Matcher m = PARTY.matcher(text);
        return m.matches() ? new Party(m.group(1), m.group(2).equals("joined")) : null;
    }

    /** "[Clan] ... joined the clan!" and similar: the member list must be requested again. */
    static boolean clanChanged(String line) {
        String text = clean(line);
        return text.startsWith("[Clan] ")
                && (text.endsWith("joined the clan!") || text.contains(" left the clan") || text.contains("kicked from the clan")
                || text.startsWith("[Clan] You joined clan ") || text.contains(" was disbanded"));
    }

    /** What the server window accepts being typed. */
    public static boolean allowed(String text) {
        return text.matches("[A-Za-z0-9]*");
    }

    /** Password as the server expects it, or empty. */
    public static String code(String text) {
        return text == null || !allowed(text) || text.length() > Settings.MAX_CODE ? "" : text.toUpperCase(Locale.ROOT);
    }

    static String key(String player) {
        return player.toLowerCase(Locale.ROOT);
    }

    /** A row of /dungeon. status 0: one can still enter. */
    record Run(String server, boolean local, String dungeon, int room, String name, int status, String difficulty,
            String opener, List<String> members) {
        String id() {
            return server + '|' + dungeon + '|' + room;
        }

        boolean closed() {
            return "PRIVATE".equals(difficulty);
        }

        /** A private dungeon requires a password: only joined when the player wrote one. */
        boolean open(boolean code) {
            return status == 0 && (code || !closed());
        }

        /** The first friend already inside, or null. */
        String friend(Set<String> friends) {
            for (String member : members) if (friends.contains(key(member))) return member;
            return members.isEmpty() && friends.contains(key(opener)) ? opener : null;
        }
    }

    /** Game to join: open, with a friend inside, whose key is owned, and not tried yet. */
    static Run pick(List<Run> runs, Set<String> friends, Set<String> keys, Set<String> done, boolean code) {
        for (Run run : runs) {
            if (run.open(code) && keys.contains(run.dungeon()) && !done.contains(run.id()) && run.friend(friends) != null) return run;
        }
        return null;
    }

    /** True when a friend may still enter a game whose key is owned: the list is worth reading again. */
    static boolean worth(List<Run> runs, Set<String> keys, Set<String> done, boolean code) {
        for (Run run : runs) if (run.open(code) && keys.contains(run.dungeon()) && !done.contains(run.id())) return true;
        return false;
    }
}
