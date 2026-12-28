package fr.zenkaismputilities;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : lignes de chat des donjons, membres du groupe, et partie à rejoindre. */
public final class DungeonLogic {
    private DungeonLogic() {}

    private static final Pattern OPENED = Pattern.compile("^\\[Dungeon\\] ([.\\w]{2,16}) opened the ");
    private static final Pattern PAID = Pattern.compile("^\\[Dungeon\\] You received \\$[\\d,.]+ for completing the dungeon!");
    private static final Pattern PARTY = Pattern.compile("^\\[DMZ-Party\\] ([.\\w]{2,16}) (joined|left) the party!?$");
    private static final Pattern PARTY_OVER = Pattern.compile("^\\[DMZ-Party\\] You (?:joined|left|disbanded) the party!?$");

    private static String clean(String line) {
        return ChatLogic.plain(line).trim();
    }

    /** Joueur qui vient d'ouvrir un donjon, ou null. */
    static String opener(String line) {
        Matcher m = OPENED.matcher(clean(line));
        return m.find() ? m.group(1) : null;
    }

    /** NONE, puis WON : victoire, les objets sont déjà donnés ; PAID : l'argent aussi, plus rien n'est attendu. */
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

    static boolean enteredRift(String line) {
        return clean(line).startsWith("[Rift] You stepped into the ");
    }

    /** exists : ce joueur est entré dans le groupe, ou l'a quitté. name null : le groupe du joueur a changé, tout oublier. */
    record Party(String name, boolean exists) {}

    static Party party(String line) {
        String text = clean(line);
        if (PARTY_OVER.matcher(text).matches()) return new Party(null, false);
        Matcher m = PARTY.matcher(text);
        return m.matches() ? new Party(m.group(1), m.group(2).equals("joined")) : null;
    }

    /** « [Clan] ... joined the clan! » et semblables : la liste des membres est à redemander. */
    static boolean clanChanged(String line) {
        String text = clean(line);
        return text.startsWith("[Clan] ") && (text.endsWith("joined the clan!") || text.contains(" left the clan") || text.contains("kicked from the clan")
                || text.startsWith("[Clan] You joined clan ") || text.contains(" was disbanded"));
    }

    /** Ce que la fenêtre du serveur accepte de taper. */
    static boolean allowed(String text) {
        return text.matches("[A-Za-z0-9]*");
    }

    /** Mot de passe tel que le serveur l'attend, ou vide. */
    static String code(String text) {
        return text == null || !allowed(text) || text.length() > Settings.MAX_CODE ? "" : text.toUpperCase(Locale.ROOT);
    }

    static String key(String player) {
        return player.toLowerCase(Locale.ROOT);
    }

    /** Une ligne de /dungeon. status 0 : on peut encore entrer. */
    record Run(String server, boolean local, String dungeon, int room, String name, int status, String difficulty, String opener, List<String> members) {
        String id() {
            return server + '|' + dungeon + '|' + room;
        }

        boolean closed() {
            return "PRIVATE".equals(difficulty);
        }

        /** Un donjon privé demande un mot de passe : rejoint seulement si le joueur en a écrit un. */
        boolean open(boolean code) {
            return status == 0 && (code || !closed());
        }

        /** Le premier des amis déjà dedans, ou null. */
        String friend(Set<String> friends) {
            for (String member : members) if (friends.contains(key(member))) return member;
            return members.isEmpty() && friends.contains(key(opener)) ? opener : null;
        }
    }

    /** Partie à rejoindre : ouverte, avec un ami dedans, dont on a la clé, et pas déjà tentée. */
    static Run pick(List<Run> runs, Set<String> friends, Set<String> keys, Set<String> done, boolean code) {
        for (Run run : runs) {
            if (run.open(code) && keys.contains(run.dungeon()) && !done.contains(run.id()) && run.friend(friends) != null) return run;
        }
        return null;
    }

    /** Vrai si un ami peut encore entrer dans une partie dont on a la clé : la liste vaut la peine d'être relue. */
    static boolean worth(List<Run> runs, Set<String> keys, Set<String> done, boolean code) {
        for (Run run : runs) if (run.open(code) && keys.contains(run.dungeon()) && !done.contains(run.id())) return true;
        return false;
    }
}
