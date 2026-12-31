package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.chat.ChatLogic;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure decisions, without Minecraft: form the lost DMZ party again. Each lobby keeps its own parties, and the server silently refuses to
 * invite someone who is still in an old party of that lobby. Finding a party on arrival therefore proves nothing: a companion is someone
 * who was seen joining, or whose party was joined. These real companions are remembered, an old party where nobody is left is quit, then
 * only one of the two invites and the other accepts.
 */
public final class PartyLogic {
    /** Time for the lobby to send the tab list and the party. */
    static final long SETTLE_MS = 4_000;
    /** When the one who should invite does not have the mod, the other does it after this delay. */
    static final long TURN_MS = 8_000;
    /** An invitation lasts 60 seconds. */
    static final long AGAIN_MS = 65_000;
    /** Apart for too long: there is no reason left to form the party again. */
    static final long FORGET_MS = 30 * 60_000L;
    /** Between two commands, and time during which "You left the party" comes from us. */
    private static final long GAP_MS = 1_500, OURS_MS = 3_000, GONE_MS = 2_000;
    private static final int TRIES = 2;

    private static final String NAME = "([.\\w]{2,16})";
    private static final Pattern JOINED = Pattern.compile(NAME + " joined the party!?"),
            INVITED = Pattern.compile("You have been invited to join " + NAME + "'s party"),
            OUT = Pattern.compile(NAME + " (?:left the party|has been kicked from the party|rejected the party invitation)"),
            KICKED = Pattern.compile("You kicked " + NAME + " from the party"),
            OVER = Pattern.compile("You (?:left|disbanded|have been kicked from) the party|" + NAME + " disbanded the party");

    enum Kind { INVITE, LEAVE, STUCK }

    record Act(Kind kind, String name) {}

    /**
     * What the client knows now. party: identifier of the party on this lobby, or null. leader: its leader, empty when unknown. members
     * and here (the tab list): without the player.
     */
    record View(String party, String leader, Collection<String> members, Collection<String> here) {}

    private static final class Mate {
        final String name;
        /** Last time together, and the lobby of that moment. */
        long together;
        int lobby;
        /** Since when they are on this lobby without being in the party, or -1. */
        long apart = -1;
        long asked = Long.MIN_VALUE / 2;
        int tries;

        Mate(String name) {
            this.name = name;
        }
    }

    private final String me;
    private final Map<String, Mate> mates = new HashMap<>();
    private String leader = "", inviter = "", party;
    private int lobby;
    private long arrived, last = Long.MIN_VALUE / 2, leaving = Long.MIN_VALUE / 2;
    private boolean left, together;
    /** Party joined by the player on this lobby: all its members are real companions. joined: it has just been joined. */
    private String chosen;
    private boolean joined;

    PartyLogic(String me) {
        this.me = me;
    }

    static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private static boolean has(Collection<String> names, String name) {
        for (String other : names) if (other.equalsIgnoreCase(name)) return true;
        return false;
    }

    boolean knows(String name) {
        return mates.containsKey(key(name));
    }

    boolean empty() {
        return mates.isEmpty();
    }

    void clear() {
        mates.clear();
        leader = "";
        chosen = null;
        joined = false;
    }

    /** New lobby: everything must be checked again, but the companions stay known. */
    public void arrive(long now) {
        lobby++;
        arrived = now;
        left = false;
        party = null;
        together = false;
        inviter = "";
        chosen = null;
        joined = false;
        // Invitations already sent still count: otherwise a former companion would be invited again on each lobby.
        for (Mate mate : mates.values()) {
            mate.apart = -1;
            mate.asked = Long.MIN_VALUE / 2;
        }
    }

    private Mate add(String name, long now) {
        Mate mate = mates.computeIfAbsent(key(name), k -> new Mate(name));
        mate.together = now;
        mate.lobby = lobby;
        mate.apart = -1;
        mate.tries = 0;
        return mate;
    }

    /** Chat line. Returns the name of the inviter when the invitation must be accepted automatically, null otherwise. */
    String line(String raw, long now) {
        String text = ChatLogic.plain(raw).trim();
        if (!text.startsWith("[DMZ-Party] ")) return null;
        text = text.substring(12).trim();
        Matcher m = INVITED.matcher(text);
        if (m.matches()) {
            inviter = m.group(1);
            return knows(inviter) ? inviter : null;
        }
        if (text.startsWith("You joined the party")) {
            // Another party, chosen by the player: the former one is forgotten.
            if (!knows(inviter)) clear();
            joined = true;
            if (!inviter.isEmpty()) {
                add(inviter, now);
                leader = inviter;
            }
        } else if (text.startsWith("You rejected the party invitation")) mates.remove(key(inviter));
        else if (OVER.matcher(text).matches()) {
            // Left, disbanded or kicked: nothing is formed again. Only the old party the mod has just quit itself does not count.
            if (now - leaving > OURS_MS) clear();
        } else if ((m = OUT.matcher(text)).matches() || (m = KICKED.matcher(text)).matches()) mates.remove(key(m.group(1)));
        else if ((m = JOINED.matcher(text)).matches()) add(m.group(1), now);
        return null;
    }

    /** At most one action at a time. acts: false during a dungeon or a time rift, we then only remember. */
    Act update(long now, View view, boolean acts) {
        if (joined && view.party() != null) {
            chosen = view.party();
            joined = false;
        }
        boolean ours = view.party() != null && view.party().equals(chosen);
        for (String name : view.members()) if (view.party() != null && has(view.here(), name) && (ours || knows(name))) add(name, now);
        mates.values().removeIf(mate -> now - mate.together > FORGET_MS);
        List<Mate> missing = new ArrayList<>();
        for (Mate mate : List.copyOf(mates.values())) {
            if (!has(view.here(), mate.name) || view.party() != null && has(view.members(), mate.name)) {
                mate.apart = -1;
                continue;
            }
            if (mate.apart < 0) mate.apart = now;
            // Same lobby, same party, but without them: they left for another party of their own accord.
            if (mate.lobby == lobby && view.party() != null && view.party().equals(party) && now - mate.together > GONE_MS)
                mates.remove(key(mate.name));
            else missing.add(mate);
        }
        together = false;
        for (String name : view.members()) together |= view.party() != null && has(view.here(), name) && knows(name);
        if (together) {
            party = view.party();
            if (missing.isEmpty() && !view.leader().isEmpty()) leader = view.leader();
        }
        if (!acts || missing.isEmpty() || now - arrived < SETTLE_MS || now - last < GAP_MS) return null;

        missing.sort((a, b) -> key(a.name).compareTo(key(b.name)));
        boolean first = first(missing), alone = view.party() == null, chief = !alone && view.leader().equalsIgnoreCase(me);
        // An old party of this lobby, with nobody known: while in it, the server refuses any invitation.
        if (!alone && !together && !left && !(first && chief) && view.members().stream().noneMatch(this::knows)
                && missing.stream().anyMatch(mate -> now - mate.apart >= SETTLE_MS)) {
            left = true;
            last = leaving = now;
            return new Act(Kind.LEAVE, "");
        }
        if (!alone && !chief) return null;
        for (Mate mate : missing) {
            if (now - mate.apart < SETTLE_MS + (first ? 0 : TURN_MS) || now - mate.asked < AGAIN_MS || mate.tries > TRIES) continue;
            mate.asked = last = now;
            // Inviting creates our party, still empty: it is not an old party to quit.
            left = true;
            return new Act(mate.tries++ < TRIES ? Kind.INVITE : Kind.STUCK, mate.name);
        }
        return null;
    }

    /**
     * Is it up to the player to invite? The former leader when present, otherwise the first in alphabetical order: both mods find the
     * same.
     */
    private boolean first(List<Mate> missing) {
        if (leader.equalsIgnoreCase(me)) return true;
        for (Mate mate : missing) if (mate.name.equalsIgnoreCase(leader)) return false;
        for (Mate mate : missing) if (key(mate.name).compareTo(key(me)) < 0) return false;
        return true;
    }
}
