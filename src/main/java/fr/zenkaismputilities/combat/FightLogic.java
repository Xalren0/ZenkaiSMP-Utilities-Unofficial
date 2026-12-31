package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.chat.ChatLogic;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: when a server fight becomes available again. */
public final class FightLogic {
    public static final String MONEY = "moneytournament", CHRISTMAS = "christmas", MENTAL = "mentaltraining";
    /** Over for longer than this (game closed meanwhile): the banner would no longer make sense. */
    public static final long LATE_MS = 10 * 60_000L;
    /** Beyond this, the stored time is wrong. */
    public static final long MAX_MS = 48 * 3_600_000L;

    /** The fight is named after its command: a future event is therefore recognised too. */
    private static final Pattern START = Pattern.compile("Defeat them all! \\(/(\\w{1,32}) leave to give up\\)$");
    /** Same line after a win, a loss or a surrender. */
    private static final Pattern WAIT = Pattern.compile("^You can fight again in ([^.]+)\\.$");
    /** Goku only talks like this for the Money Tournament; he rounds up to the next minute. */
    private static final Pattern GOKU = Pattern.compile("^Goku: Take a breather, champ! You can fight again in ([^.]+)\\.$");
    private static final Pattern NONE_LEFT = Pattern.compile("^\\w+ fights left: 0/\\d+$");
    private static final Pattern PART = Pattern.compile("(\\d{1,4})\\s*([dhms])");

    private String current;
    private boolean fighting;
    private long startedAt;
    /** Beyond this, the end of the fight was missed (disconnection). */
    private static final long LONGEST_MS = 20 * 60_000L;

    /** An event fight is in progress. */
    boolean fighting(long now) {
        return fighting && now - startedAt < LONGEST_MS;
    }

    /** Reads a chat line and updates the end times. Returns the fight that starts, null otherwise. */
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
        // No fight left today: the alert would be wrong.
        if (current != null && NONE_LEFT.matcher(text).find()) ready.remove(current);
        Matcher goku = GOKU.matcher(text);
        if (goku.find()) {
            long ms = duration(goku.group(1));
            // Only when the end of the fight was not seen: the known time is more accurate.
            if (ms > 0) ready.putIfAbsent(MONEY, now + ms);
        }
        return null;
    }

    /** A fight that became available again, only once; null when there is none. */
    public static String due(Map<String, Long> ready, long now) {
        for (Iterator<Map.Entry<String, Long>> it = ready.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Long> entry = it.next();
            if (now < entry.getValue()) continue;
            it.remove();
            if (now - entry.getValue() <= LATE_MS) return entry.getKey();
        }
        return null;
    }

    /** "7h 25m" in milliseconds, 0 when it is not a duration. */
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
