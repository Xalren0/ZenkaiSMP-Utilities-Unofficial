package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Décisions pures, sans Minecraft : reformer la DMZ party perdue. Chaque lobby garde ses propres groupes, et le serveur refuse sans
 * rien dire d'inviter quelqu'un qui est encore dans un vieux groupe de ce lobby. Trouver un groupe en arrivant ne prouve donc rien :
 * un compagnon est quelqu'un qu'on a vu rejoindre, ou dont on a rejoint le groupe. On retient ces vrais compagnons, on quitte
 * un vieux groupe où plus personne n'est là, puis un seul des deux invite et l'autre accepte.
 */
final class PartyLogic {
    /** Le temps que le lobby envoie le tab et le groupe. */
    static final long SETTLE_MS = 4_000;
    /** Si celui qui devait inviter n'a pas le mod, l'autre s'en charge après ce délai. */
    static final long TURN_MS = 8_000;
    /** Une invitation dure 60 secondes. */
    static final long AGAIN_MS = 65_000;
    /** Séparés depuis trop longtemps : le groupe n'a plus de raison d'être reformé. */
    static final long FORGET_MS = 30 * 60_000L;
    /** Entre deux commandes, et durée pendant laquelle « You left the party » vient de nous. */
    private static final long GAP_MS = 1_500, OURS_MS = 3_000, GONE_MS = 2_000;
    private static final int TRIES = 2;

    private static final String NAME = "([.\\w]{2,16})";
    private static final Pattern JOINED = Pattern.compile(NAME + " joined the party!?"), INVITED = Pattern.compile("You have been invited to join " + NAME + "'s party"),
            OUT = Pattern.compile(NAME + " (?:left the party|has been kicked from the party|rejected the party invitation)"), KICKED = Pattern.compile("You kicked " + NAME + " from the party"),
            OVER = Pattern.compile("You (?:left|disbanded|have been kicked from) the party|" + NAME + " disbanded the party");

    enum Kind { INVITE, LEAVE, STUCK }

    record Act(Kind kind, String name) {}

    /**
     * Ce que le client sait maintenant. party : identifiant du groupe sur ce lobby, ou null. leader : son chef, vide si inconnu.
     * members et here (le tab) : sans le joueur lui-même.
     */
    record View(String party, String leader, Collection<String> members, Collection<String> here) {}

    private static final class Mate {
        final String name;
        /** Dernière fois ensemble, et le lobby de ce moment. */
        long together;
        int lobby;
        /** Depuis quand il est sur ce lobby sans être dans le groupe, ou -1. */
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
    /** Groupe rejoint par le joueur sur ce lobby : tous ses membres sont de vrais compagnons. joined : il vient de le rejoindre. */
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

    /** Nouveau lobby : tout est à revérifier, mais les compagnons restent connus. */
    void arrive(long now) {
        lobby++;
        arrived = now;
        left = false;
        party = null;
        together = false;
        inviter = "";
        chosen = null;
        joined = false;
        // Les invitations déjà faites comptent toujours : sinon un ancien compagnon serait réinvité à chaque lobby.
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

    /** Ligne de chat. Rend le nom de celui qui invite s'il faut accepter tout seul, sinon null. */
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
            // Un autre groupe, choisi par le joueur : l'ancien est oublié.
            if (!knows(inviter)) clear();
            joined = true;
            if (!inviter.isEmpty()) {
                add(inviter, now);
                leader = inviter;
            }
        } else if (text.startsWith("You rejected the party invitation")) mates.remove(key(inviter));
        else if (OVER.matcher(text).matches()) {
            // Parti, dissous ou exclu : on ne reforme rien. Seul le vieux groupe que le mod vient de quitter lui-même ne compte pas.
            if (now - leaving > OURS_MS) clear();
        } else if ((m = OUT.matcher(text)).matches() || (m = KICKED.matcher(text)).matches()) mates.remove(key(m.group(1)));
        else if ((m = JOINED.matcher(text)).matches()) add(m.group(1), now);
        return null;
    }

    /** Une action au plus à la fois. acts : faux pendant un donjon ou une timerift, on ne fait alors que retenir. */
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
            // Même lobby, même groupe, mais sans lui : il est parti dans un autre groupe de son plein gré.
            if (mate.lobby == lobby && view.party() != null && view.party().equals(party) && now - mate.together > GONE_MS) mates.remove(key(mate.name));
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
        // Un vieux groupe de ce lobby, sans personne de connu : tant qu'on y est, le serveur refuse toute invitation.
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
            // Inviter crée notre groupe, encore vide : ce n'est pas un vieux groupe à quitter.
            left = true;
            return new Act(mate.tries++ < TRIES ? Kind.INVITE : Kind.STUCK, mate.name);
        }
        return null;
    }

    /** Est-ce au joueur d'inviter ? L'ancien chef s'il est là, sinon le premier par ordre alphabétique : les deux mods trouvent pareil. */
    private boolean first(List<Mate> missing) {
        if (leader.equalsIgnoreCase(me)) return true;
        for (Mate mate : missing) if (mate.name.equalsIgnoreCase(leader)) return false;
        for (Mate mate : missing) if (key(mate.name).compareTo(key(me)) < 0) return false;
        return true;
    }
}
