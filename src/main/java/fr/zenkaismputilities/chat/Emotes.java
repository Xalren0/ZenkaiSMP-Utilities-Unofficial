package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server emotes, read from the ZenkaiExtra table (:wilted_flower: and the others). The ones written most in the chat come first in the
 * bar. Without ZenkaiExtra, no bar.
 */
public final class Emotes {
    private Emotes() {}

    public record Emote(String glyph, String name) {}

    private static final String PACKAGE = "com.nonopichy.yggdrasilremake.common.zenkai.emoji.";
    /** At the start: first those collected from the server logs, then classics. */
    private static final String[] FIRST = {"sob", "wilted_flower", "skull", "relieved", "sunglasses", "expressionless", "no_mouth",
            "pensive", "eyes", "joy", "fire", "pray", "heart", "tada"};
    /** Beyond this, all counts are halved: recent habits weigh more. */
    private static final int MOST = 300, KINDS = 150, AUTO = 14;

    private static boolean searched;
    private static Method byName, byGlyph, plain, glyph, name, names, variant, all;

    /** words: all its names, for the search. */
    record Known(Emote emote, String words, boolean variant) {}

    private static List<Known> known;

    public static boolean ready() {
        if (!searched) {
            searched = true;
            try {
                Class<?> table = Class.forName(PACKAGE + "EmojiTable"), entry = Class.forName(PACKAGE + "EmojiTable$Entry");
                glyph = entry.getMethod("glyph");
                name = entry.getMethod("name");
                byGlyph = table.getMethod("byGlyph", int.class);
                plain = Class.forName(PACKAGE + "EmojiText").getMethod("toPlainText", String.class);
                names = entry.getMethod("names");
                variant = entry.getMethod("variant");
                all = table.getMethod("all");
                byName = table.getMethod("byName", String.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                ZenkaiSMPUtilities.LOGGER.info("ZenkaiExtra emotes not found, no emote bar");
            }
        }
        return byName != null;
    }

    private static Emote find(Method method, Object key) {
        if (!ready()) return null;
        try {
            Object entry = method.invoke(null, key);
            return entry == null ? null : new Emote((String) glyph.invoke(entry), (String) name.invoke(entry));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Counts the emotes of a player message, once each: spam does not count. */
    static void learn(String line) {
        boolean symbols = false;
        for (int i = 0; i < line.length() && !symbols; i++) symbols = line.charAt(i) >= 0x2000;
        if (!symbols || !Settings.get().chat.emoteBar || !ready()) return;
        String body = ChatLogic.body(line);
        if (body == null) return;
        Map<String, Integer> counts = Settings.get().chat.emotes;
        Set<Integer> seen = new HashSet<>();
        body.codePoints().filter(code -> code >= 0x2000 && seen.add(code)).forEach(code -> {
            Emote emote = find(byGlyph, code);
            if (emote != null) counts.merge(emote.name(), 1, Integer::sum);
        });
        if (counts.size() > KINDS || counts.values().stream().anyMatch(n -> n > MOST)) {
            counts.replaceAll((id, n) -> n / 2);
            counts.values().removeIf(n -> n <= 0);
        }
    }

    /** All those of the server, skin tone variants last. Read only once. */
    static List<Known> all() {
        if (known != null) return known;
        List<Known> list = new ArrayList<>();
        if (ready()) {
            try {
                for (Object entry : (List<?>) all.invoke(null)) {
                    list.add(new Known(new Emote((String) glyph.invoke(entry), (String) name.invoke(entry)),
                            String.join(" ", ((List<?>) names.invoke(entry)).stream().map(String::valueOf).toList()),
                            (boolean) variant.invoke(entry)));
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Emote list not readable", e);
            }
        }
        // The sort keeps the server order within each half.
        list.sort(Comparator.comparing(Known::variant));
        return known = list;
    }

    /** The bar: the player's choice in their order, otherwise the most used ones. */
    static List<Emote> bar() {
        List<String> pick = Settings.get().chat.emotePick;
        if (pick == null) return top(AUTO);
        List<Emote> list = new ArrayList<>();
        for (String id : pick) {
            Emote emote = find(byName, id);
            if (emote != null) list.add(emote);
        }
        return list;
    }

    private static int chosen;

    /** Number of player emotes in the last bar read. */
    static int chosen() {
        return chosen;
    }

    static List<Emote> barThenAll() {
        List<Emote> list = new ArrayList<>(bar());
        // Bar emptied by the player: it keeps a few slots so that the wheel is still useful.
        chosen = list.isEmpty() ? AUTO : list.size();
        Set<Emote> seen = new HashSet<>(list);
        for (Known each : all()) if (seen.add(each.emote())) list.add(each.emote());
        return list;
    }

    public static List<Emote> top(int size) {
        if (!ready()) return List.of();
        Map<String, Integer> counts = Settings.get().chat.emotes;
        List<String> names = new ArrayList<>(List.of(FIRST));
        for (String id : counts.keySet()) if (!names.contains(id)) names.add(id);
        // A small head start for the initial ones, quickly caught up.
        names.sort((a, b) -> Integer.compare(score(b, counts), score(a, counts)));
        List<Emote> list = new ArrayList<>();
        for (String id : names) {
            Emote emote = find(byName, id);
            if (emote != null && list.size() < size) list.add(emote);
        }
        return list;
    }

    private static int score(String id, Map<String, Integer> counts) {
        int start = 0;
        for (int i = 0; i < FIRST.length; i++) if (FIRST[i].equals(id)) start = FIRST.length - i;
        return counts.getOrDefault(id, 0) + start;
    }

    /** Text to copy: real emotes, without the symbols that only the server font can draw. */
    static String plain(String text) {
        if (ready()) {
            try {
                text = (String) plain.invoke(null, text);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // Text kept as is.
            }
        }
        StringBuilder out = new StringBuilder();
        text.codePoints().filter(code -> Character.getType(code) != Character.PRIVATE_USE).forEach(out::appendCodePoint);
        return out.toString().replaceAll(" {2,}", " ").replaceAll("(?m)^ | $", "").strip();
    }
}
