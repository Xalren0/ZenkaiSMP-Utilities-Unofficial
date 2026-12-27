package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lit dans le chat les planètes détruites par le joueur et leur loot, sans rien du jeu. Le serveur envoie, dans l'ordre :
 * « +168 Coal, +4 Raw Copper (100% of Zoon) », ce qui est entré dans l'inventaire, absent s'il est plein ;
 * « Inventory full! Still owed: 212 Coal, 68 Raw Copper (...) », le reste du loot de cette planète, livré plus tard ;
 * « Zoon was destroyed! (1 fighter rewarded) », envoyé à tout le monde. Seul, il parle de la planète d'un autre.
 */
final class PlanetLogic {
    /** Au-delà, une ligne sans suite ne va plus avec la destruction annoncée. */
    static final long TOGETHER_MS = 3000;

    /** share : part du joueur en %. loot : ce qui est reçu et ce qui reste dû, que le serveur livre ensuite. */
    record Destroyed(String planet, int share, Map<String, Integer> loot) {}

    private static final Pattern GOT = Pattern.compile("(\\+.+) \\((\\d{1,3})% of (.{1,128})\\)");
    private static final Pattern OWED = Pattern.compile("Inventory full! Still owed: (.+) \\(delivered automatically.*\\)");
    private static final Pattern GONE = Pattern.compile("(.{1,128}) was destroyed! \\(\\d+ fighters? rewarded\\)");
    private static final Pattern ITEM = Pattern.compile("\\+?([\\d.,]*\\d) (.+)");

    private String planet;
    private int share;
    private Map<String, Integer> got, left;
    private long at;

    /** Renvoie la planète que le joueur vient de détruire, ou null. */
    Destroyed read(String line, long now) {
        // Presque tout le chat s'arrête ici.
        if (!line.endsWith(")")) return null;
        String text = ChatLogic.plain(line).trim();
        Destroyed late = expired(now);
        Matcher m = GOT.matcher(text);
        if (m.matches()) {
            Map<String, Integer> items = items(m.group(1));
            if (items == null) return late;
            if (late == null && planet != null) late = finish(planet);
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
            left = items;
            at = now;
            return late;
        }
        m = GONE.matcher(text);
        if (!m.matches() || planet == null && left == null || planet != null && !planet.equals(m.group(1))) return late;
        return finish(m.group(1));
    }

    /** Loot reçu sans l'annonce qui devait suivre : la planète compte quand même. */
    Destroyed expired(long now) {
        if (planet == null && left == null || now - at <= TOGETHER_MS) return null;
        if (planet != null) return finish(planet);
        // Un reste dû seul, sans nom de planète.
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

    /** « +168 Coal, +4 Raw Copper » ; null si une partie ne se lit pas. */
    static Map<String, Integer> items(String text) {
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

    // ------------------------------------------------------------------ totaux

    /** Totaux d'une planète, ou de tout l'historique. */
    static final class Total {
        int times;
        long last;
        final Map<String, Long> loot = new LinkedHashMap<>();

        void add(long time, Map<String, Integer> items) {
            times++;
            last = Math.max(last, time);
            items.forEach((name, n) -> loot.merge(name, (long) n, Long::sum));
        }

        /** Le loot, du plus gros au plus petit. */
        List<Map.Entry<String, Long>> sorted() {
            List<Map.Entry<String, Long>> list = new ArrayList<>(loot.entrySet());
            list.sort(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()));
            return list;
        }
    }

    /** 1234 reste entier, 12345 devient 12.3k. */
    static String compact(long n) {
        if (n < 10000) return "" + n;
        double value = n;
        for (String unit : new String[]{"k", "M"}) {
            value /= 1000;
            if (value < 999.95) return (value < 100 ? String.format(Locale.ROOT, "%.1f", value).replace(".0", "") : "" + Math.round(value)) + unit;
        }
        return Math.round(value / 1000) + "G";
    }
}
