package fr.zenkaismputilities;

import java.util.Iterator;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : quand un combat du serveur redevient disponible. */
public final class FightLogic {
    public static final String MONEY = "moneytournament", CHRISTMAS = "christmas", MENTAL = "mentaltraining";
    /** Fini depuis plus longtemps (jeu fermé entre-temps) : l'annonce n'aurait plus de sens. */
    public static final long LATE_MS = 10 * 60_000L;
    /** Au-delà, l'heure enregistrée est fausse. */
    static final long MAX_MS = 48 * 3_600_000L;

    /** Le nom du combat est celui de sa commande : un futur événement est donc reconnu aussi. */
    private static final Pattern START = Pattern.compile("Defeat them all! \\(/(\\w{1,32}) leave to give up\\)$");
    /** Même ligne après une victoire, une défaite ou un abandon. */
    private static final Pattern WAIT = Pattern.compile("^You can fight again in ([^.]+)\\.$");
    /** Goku ne parle ainsi que pour le Money Tournament ; il arrondit à la minute du dessus. */
    private static final Pattern GOKU = Pattern.compile("^Goku: Take a breather, champ! You can fight again in ([^.]+)\\.$");
    private static final Pattern NONE_LEFT = Pattern.compile("^\\w+ fights left: 0/\\d+$");
    private static final Pattern PART = Pattern.compile("(\\d{1,4})\\s*([dhms])");

    private String current;
    private boolean fighting;
    private long startedAt;
    /** Au-delà, la fin du combat a été manquée (déconnexion). */
    private static final long LONGEST_MS = 20 * 60_000L;

    /** Un combat d'événement est en cours. */
    boolean fighting(long now) {
        return fighting && now - startedAt < LONGEST_MS;
    }

    /** Lit une ligne du chat et met à jour les heures de fin. Renvoie le combat qui commence, sinon null. */
    public String read(String line, long now, Map<String, Long> ready) {
        if (ChatLogic.sender(line) != null) return null;
        String text = ChatLogic.plain(line).trim();
        Matcher start = START.matcher(text);
        if (start.find()) {
            current = start.group(1);
            fighting = true;
            startedAt = now;
            ready.remove(current);
            return current;
        }
        Matcher wait = WAIT.matcher(text);
        if (wait.find()) {
            long ms = duration(wait.group(1));
            if (fighting && ms > 0) ready.put(current, now + ms);
            fighting = false;
            return null;
        }
        // Plus aucun combat aujourd'hui : l'alerte serait fausse.
        if (current != null && NONE_LEFT.matcher(text).find()) ready.remove(current);
        Matcher goku = GOKU.matcher(text);
        if (goku.find()) {
            long ms = duration(goku.group(1));
            // Seulement si la fin du combat n'a pas été vue : l'heure connue est plus précise.
            if (ms > 0) ready.putIfAbsent(MONEY, now + ms);
        }
        return null;
    }

    /** Un combat redevenu disponible, une seule fois ; null s'il n'y en a pas. */
    public static String due(Map<String, Long> ready, long now) {
        for (Iterator<Map.Entry<String, Long>> it = ready.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Long> entry = it.next();
            if (now < entry.getValue()) continue;
            it.remove();
            if (now - entry.getValue() <= LATE_MS) return entry.getKey();
        }
        return null;
    }

    /** "7h 25m" en millisecondes, 0 si ce n'est pas une durée. */
    static long duration(String text) {
        Matcher part = PART.matcher(text);
        long ms = 0;
        while (part.find()) {
            long unit = switch (part.group(2)) {
                case "d" -> 86_400_000L;
                case "h" -> 3_600_000L;
                case "m" -> 60_000L;
                default -> 1_000L;
            };
            ms += Long.parseLong(part.group(1)) * unit;
        }
        return ms;
    }
}
