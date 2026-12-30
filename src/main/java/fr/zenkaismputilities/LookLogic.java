package fr.zenkaismputilities;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Skin par pièce d'armure : déblocage, et message envoyé un code à la fois aux autres joueurs du mod. */
final class LookLogic {
    private LookLogic() {}

    static final int PARTS = 4;
    /** Une tenue gardée moins longtemps n'est peut-être que prêtée. */
    static final long HOLD = 180_000;

    // ------------------------------------------------------------------ message

    /** Codes laissés libres par les tenues entières, qui sont lues seules. */
    private static final int[] DIGITS = {10, 11, 12, 13, 14, 15, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26};
    private static final int REPEAT = 27, START = 28;
    /** Au repos, dit que des pièces sont choisies. */
    static final int REST = 29;

    /** Vrai pour tout code qui dit « des pièces sont choisies », pendant le message ou au repos. */
    static boolean speaks(int code) {
        return code == REPEAT || code == START || code == REST || digit(code) >= 0;
    }

    private static int digit(int code) {
        return Arrays.binarySearch(DIGITS, code);
    }

    /** list : empreinte de la liste des tenues ; deux listes différentes ne se comprennent pas, et rien ne change. */
    private static int check(int[] look, int list) {
        int sum = list;
        for (int id : look) sum = sum * 31 + id;
        return (sum ^ sum >>> 8 ^ sum >>> 16) & 0xFF;
    }

    /** look : pieds, jambes, torse, tête ; de 0 (rien) à 255. Deux codes qui se suivent sont toujours différents. */
    static int[] encode(int[] look, int list) {
        int[] bytes = Arrays.copyOf(look, PARTS + 1), codes = new int[bytes.length * 2 + 1];
        bytes[PARTS] = check(look, list);
        codes[0] = START;
        for (int i = 1; i < codes.length; i++) {
            int value = bytes[(i - 1) / 2];
            int code = DIGITS[(i & 1) == 1 ? value >> 4 : value & 15];
            codes[i] = code == codes[i - 1] ? REPEAT : code;
        }
        return codes;
    }

    /** Ce qu'un joueur a dit. Un code perdu rend le message faux : il est oublié, le précédent reste. */
    static final class Ear {
        private final int[] digits = new int[PARTS * 2 + 2];
        private int at = -1, last = -1;
        int[] look;

        void hear(int code, int list) {
            if (code == last) return;
            last = code;
            if (code == START) {
                at = 0;
                return;
            }
            if (at < 0) return;
            int digit = code == REPEAT ? at == 0 ? -1 : digits[at - 1] : digit(code);
            if (digit < 0) {
                at = -1;
                return;
            }
            digits[at++] = digit;
            if (at < digits.length) return;
            at = -1;
            int[] heard = new int[PARTS];
            for (int i = 0; i < PARTS; i++) heard[i] = digits[i * 2] << 4 | digits[i * 2 + 1];
            if ((digits[PARTS * 2] << 4 | digits[PARTS * 2 + 1]) == check(heard, list)) look = heard;
        }
    }

    // ------------------------------------------------------------------ déblocage

    /** Depuis quand chaque pièce est portée ou rangée chez le joueur. */
    static final class Held {
        private final Map<String, Long> since = new HashMap<>();

        /** own : portées ou rangées ; carried : dans l'inventaire, l'attente continue sans commencer. Rend celles à débloquer. */
        Set<String> update(Set<String> own, Set<String> carried, long now) {
            since.keySet().removeIf(piece -> !own.contains(piece) && !carried.contains(piece));
            for (String piece : own) since.putIfAbsent(piece, now);
            Set<String> ready = new HashSet<>();
            since.forEach((piece, at) -> {
                if (now - at >= HOLD) ready.add(piece);
            });
            return ready;
        }
    }

    private static final Pattern GEMS = Pattern.compile("^Purchased (.+?) for [\\d,.]+ Gems\\b.*"),
            MARKET = Pattern.compile("^(?:\\S{1,3} +)?Bought \\d+x (.+?) for \\$[\\d,.]+.*");

    /** Tenue entière achetée au gemshop, ou null. */
    static String gems(String line) {
        Matcher found = GEMS.matcher(line);
        return found.matches() ? found.group(1).strip() : null;
    }

    /** Objet acheté à l'hôtel des ventes, ou null. */
    static String market(String line) {
        Matcher found = MARKET.matcher(line);
        return found.matches() ? found.group(1).strip() : null;
    }

    static String key(String set, int part) {
        return set + "#" + part;
    }

    /** Emplacement de cette pièce dans les présets. */
    static String slot(int part) {
        return "armor" + part;
    }

    static final List<String> SLOTS = List.of(slot(0), slot(1), slot(2), slot(3));
}
