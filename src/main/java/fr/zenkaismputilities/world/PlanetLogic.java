package fr.zenkaismputilities.world;

import fr.zenkaismputilities.chat.ChatLogic;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads in the chat the planets destroyed by the player and their loot, without anything from the game. The server sends, in order: "+168
 * Coal, +4 Raw Copper (100% of Zoon)", what went into the inventory, absent when it is full; "Inventory full! Still owed: 212 Coal, 68
 * Raw Copper (...)", the rest of the loot of this planet, delivered later; "Zoon was destroyed! (1 fighter rewarded)", sent to everyone.
 * Alone, it is about someone else's planet.
 */
public final class PlanetLogic {
    /** Beyond this, a line without a follow-up no longer goes with the announced destruction. */
    public static final long TOGETHER_MS = 3000;

    /** share: the player's share in %. loot: what is received and what is still owed, which the server delivers afterwards. */
    public record Destroyed(String planet, int share, Map<String, Integer> loot) {}

    private static final Pattern GOT = Pattern.compile("(\\+.+) \\((\\d{1,3})% of (.{1,128})\\)");
    private static final Pattern OWED = Pattern.compile("Inventory full! Still owed: (.+) \\(delivered automatically.*\\)");
    private static final Pattern GONE = Pattern.compile("(.{1,128}) was destroyed! \\(\\d+ fighters? rewarded\\)");
    private static final Pattern ITEM = Pattern.compile("\\+?([\\d.,]*\\d) (.+)");

    /** Time during which the loot of a planet may still fall into the inventory. */
    private static final long LOOT_MS = 5000, OWED_MS = 10_000;

    private long lootUntil;
    private boolean owed;

    /** True as long as loot may still arrive. What is owed waits for room, however long that takes. */
    public boolean delivering(boolean full, long now) {
        if (owed && full) lootUntil = now + OWED_MS;
        if (now >= lootUntil) owed = false;
        return now < lootUntil;
    }

    private String planet;
    private int share;
    private Map<String, Integer> got, left;
    private long at;

    /** Returns the planet the player has just destroyed, or null. */
    public Destroyed read(String line, long now) {
        // Almost all the chat stops here.
        if (!line.endsWith(")")) return null;
        String text = ChatLogic.plain(line).trim();
        Destroyed late = expired(now);
        Matcher m = GOT.matcher(text);
        if (m.matches()) {
            Map<String, Integer> items = items(m.group(1));
            if (items == null) return late;
            if (late == null && planet != null) late = finish(planet);
            lootUntil = Math.max(lootUntil, now + LOOT_MS);
            planet = m.group(3);
            share = Math.min(100, Integer.parseInt(m.group(2)));
            got = items;
            left = null;
            at = now;
            return late;
        }
        m = OWED.matcher(text);
        if (m.matches()) {
            Map<String, Integer> items = items(m.group(1));
            if (items == null) return late;
            owed = true;
            lootUntil = now + OWED_MS;
            left = items;
            at = now;
            return late;
        }
        m = GONE.matcher(text);
        if (!m.matches() || planet == null && left == null || planet != null && !planet.equals(m.group(1))) return late;
        return finish(m.group(1));
    }

    /** Loot received without the announcement that should follow: the planet counts anyway. */
    public Destroyed expired(long now) {
        if (planet == null && left == null || now - at <= TOGETHER_MS) return null;
        if (planet != null) return finish(planet);
        // A remainder owed alone, without the name of a planet.
        left = null;
        return null;
    }

    private Destroyed finish(String name) {
        Map<String, Integer> loot = got == null ? new LinkedHashMap<>() : new LinkedHashMap<>(got);
        if (left != null) left.forEach((item, n) -> loot.merge(item, n, Integer::sum));
        Destroyed result = new Destroyed(name, planet == null ? 100 : share, loot);
        planet = null;
        got = left = null;
        return result;
    }

    /** "+168 Coal, +4 Raw Copper"; null when a part cannot be read. */
    public static Map<String, Integer> items(String text) {
        Map<String, Integer> items = new LinkedHashMap<>();
        for (String part : text.split(", (?=\\+?\\d)")) {
            Matcher m = ITEM.matcher(part.trim());
            if (!m.matches()) return null;
            String digits = m.group(1).replaceAll("\\D", "");
            if (digits.length() > 9) return null;
            items.merge(m.group(2).trim(), Integer.parseInt(digits), Integer::sum);
        }
        return items;
    }

    // ------------------------------------------------------------------ totals

    /** Totals of a planet, or of the whole history. */
    static final class Total {
        int times;
        long last;
        final Map<String, Long> loot = new LinkedHashMap<>();

        void add(long time, Map<String, Integer> items) {
            times++;
            last = Math.max(last, time);
            items.forEach((name, n) -> loot.merge(name, (long) n, Long::sum));
        }

        /** The loot, from the largest to the smallest. */
        List<Map.Entry<String, Long>> sorted() {
            List<Map.Entry<String, Long>> list = new ArrayList<>(loot.entrySet());
            list.sort(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()));
            return list;
        }
    }

    /** 1234 stays whole, 12345 becomes 12.3k. */
    public static String compact(long n) {
        if (n < 10000) return "" + n;
        double value = n;
        for (String unit : new String[]{"k", "M"}) {
            value /= 1000;
            if (value < 999.95) return (value < 100 ? String.format(Locale.ROOT, "%.1f", value).replace(".0", "")
                    : "" + Math.round(value)) + unit;
        }
        return Math.round(value / 1000) + "G";
    }
}
