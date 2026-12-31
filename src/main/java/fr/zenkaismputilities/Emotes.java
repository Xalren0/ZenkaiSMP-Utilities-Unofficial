package fr.zenkaismputilities;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Émotes du serveur, lues dans la table de ZenkaiExtra (:wilted_flower: et les autres). Les plus écrites dans le chat
 * passent devant dans la barre. Sans ZenkaiExtra, pas de barre.
 */
final class Emotes {
    private Emotes() {}

    record Emote(String glyph, String name) {}

    private static final String PACKAGE = "com.nonopichy.yggdrasilremake.common.zenkai.emoji.";
    /** Au départ : d'abord celles relevées dans les logs du serveur, puis des classiques. */
    private static final String[] FIRST = {"sob", "wilted_flower", "skull", "relieved", "sunglasses", "expressionless", "no_mouth",
            "pensive", "eyes", "joy", "fire", "pray", "heart", "tada"};
    /** Au-delà, tous les comptes sont divisés par deux : les habitudes récentes pèsent plus. */
    private static final int MOST = 300, KINDS = 150, AUTO = 14;

    private static boolean searched;
    private static Method byName, byGlyph, plain, glyph, name, names, variant, all;

    /** words : tous ses noms, pour la recherche. */
    record Known(Emote emote, String words, boolean variant) {}

    private static List<Known> known;

    static boolean ready() {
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

    /** Compte les émotes d'un message de joueur, une fois chacune : le spam ne compte pas. */
    static void learn(String line) {
        boolean symbols = false;
        for (int i = 0; i < line.length() && !symbols; i++) symbols = line.charAt(i) >= 0x2000;
        if (!symbols || !Settings.get().emoteBar || !ready()) return;
        String body = ChatLogic.body(line);
        if (body == null) return;
        Map<String, Integer> counts = Settings.get().emotes;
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

    /** Toutes celles du serveur, les variantes de couleur de peau en dernier. Lues une seule fois. */
    static List<Known> all() {
        if (known != null) return known;
        List<Known> list = new ArrayList<>();
        if (ready()) {
            try {
                for (Object entry : (List<?>) all.invoke(null)) {
                    list.add(new Known(new Emote((String) glyph.invoke(entry), (String) name.invoke(entry)), String.join(" ", ((List<?>) names.invoke(entry)).stream().map(String::valueOf).toList()), (boolean) variant.invoke(entry)));
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Emote list not readable", e);
            }
        }
        // Le tri garde l'ordre du serveur dans chaque moitié.
        list.sort(java.util.Comparator.comparing(Known::variant));
        return known = list;
    }

    /** La barre : le choix du joueur dans son ordre, sinon les plus utilisées. */
    static List<Emote> bar() {
        List<String> pick = Settings.get().emotePick;
        if (pick == null) return top(AUTO);
        List<Emote> list = new ArrayList<>();
        for (String id : pick) {
            Emote emote = find(byName, id);
            if (emote != null) list.add(emote);
        }
        return list;
    }

    private static int chosen;

    /** Nombre d'émotes du joueur dans la dernière barre lue. */
    static int chosen() {
        return chosen;
    }

    static List<Emote> barThenAll() {
        List<Emote> list = new ArrayList<>(bar());
        // Barre vidée par le joueur : elle garde quelques cases, pour que la molette serve encore.
        chosen = list.isEmpty() ? AUTO : list.size();
        Set<Emote> seen = new HashSet<>(list);
        for (Known each : all()) if (seen.add(each.emote())) list.add(each.emote());
        return list;
    }

    static List<Emote> top(int size) {
        if (!ready()) return List.of();
        Map<String, Integer> counts = Settings.get().emotes;
        List<String> names = new ArrayList<>(List.of(FIRST));
        for (String id : counts.keySet()) if (!names.contains(id)) names.add(id);
        // Une petite avance pour celles du départ, vite rattrapée.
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

    /** Texte à copier : vraies émotes, sans les symboles que seule la police du serveur sait dessiner. */
    static String plain(String text) {
        if (ready()) {
            try {
                text = (String) plain.invoke(null, text);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // Texte gardé tel quel.
            }
        }
        StringBuilder out = new StringBuilder();
        text.codePoints().filter(code -> Character.getType(code) != Character.PRIVATE_USE).forEach(out::appendCodePoint);
        return out.toString().replaceAll(" {2,}", " ").replaceAll("(?m)^ | $", "").strip();
    }
}
