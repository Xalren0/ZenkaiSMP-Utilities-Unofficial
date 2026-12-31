package fr.zenkaismputilities;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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

    private static int[] digits(int[] codes, int from, int... bytes) {
        for (int i = 0; i < codes.length - from; i++) {
            int code = DIGITS[(i & 1) == 0 ? bytes[i / 2] >> 4 : bytes[i / 2] & 15];
            codes[from + i] = code == codes[from + i - 1] ? REPEAT : code;
        }
        return codes;
    }

    /** look : pieds, jambes, torse, tête ; de 0 (rien) à 255. Deux codes qui se suivent sont toujours différents. */
    static int[] encode(int[] look, int list) {
        int[] codes = new int[PARTS * 2 + 3];
        codes[0] = START;
        return digits(codes, 1, look[0], look[1], look[2], look[3], check(look, list));
    }

    /**
     * Tenue apprise d'avance sans être montrée, pour la porter ensuite en trois codes. Une version plus ancienne du mod
     * n'y entend que « au repos ».
     */
    static int[] announce(int[] look, int list) {
        int[] codes = new int[PARTS * 2 + 4];
        codes[0] = REST;
        codes[1] = REPEAT;
        return digits(codes, 2, check(look, list) ^ 0xFF, look[0], look[1], look[2], look[3]);
    }

    /** Porter une tenue déjà apprise, à dire depuis le repos. */
    static int[] select(int[] look, int list) {
        int[] codes = new int[4];
        codes[0] = REST;
        codes[1] = REPEAT;
        return digits(codes, 2, check(look, list));
    }

    /** Numéro sous lequel une tenue est apprise. */
    static int number(int[] look, int list) {
        return check(look, list);
    }

    /** Vrai si cette tenue peut être apprise : son annonce ne doit pas ressembler à une autre déjà apprise. */
    static boolean clear(int number, Set<Integer> learned) {
        return !learned.contains(number) && !learned.contains(number ^ 0xFF);
    }

    /**
     * Parties du corps cachées : quatre chiffres entre deux repos. Une version plus ancienne du mod n'y entend rien.
     */
    static int[] limbs(int value) {
        int[] codes = new int[6];
        codes[0] = codes[5] = REST;
        int check = LimbLogic.check(value);
        int[] all = {value >> 4, value & 15, check >> 4, check & 15};
        for (int i = 0; i < 4; i++) codes[i + 1] = i > 0 && DIGITS[all[i]] == codes[i] ? REPEAT : DIGITS[all[i]];
        return codes;
    }

    /** Ce qu'un joueur a dit. Un code perdu rend le message faux : il est oublié, le précédent reste. */
    static final class Ear {
        private static final int LEARNED_MAX = 32;
        private final int[] digits = new int[PARTS * 2 + 2];
        private final Map<Integer, int[]> learned = new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Integer, int[]> eldest) {
                return size() > LEARNED_MAX;
            }
        };
        private int at = -1, last = -1;
        private boolean quiet, tried;
        private int[] before;
        private final int[] part = new int[4];
        private int partAt = -1;
        int[] look;
        /** Parties du corps cachées. */
        int limbs;

        void hear(int code, int list) {
            if (code == last) return;
            boolean rested = last == REST;
            last = code;
            if (limb(code, rested)) return;
            if (code == START || code == REPEAT && at < 0 && rested) {
                at = 0;
                quiet = code == REPEAT;
                tried = false;
                return;
            }
            if (at < 0) return;
            int digit = code == REPEAT ? at == 0 ? -1 : digits[at - 1] : digit(code);
            if (digit < 0) {
                at = -1;
                return;
            }
            digits[at++] = digit;
            if (quiet && at == 2 && learned.containsKey(value(0))) {
                before = look;
                look = learned.get(value(0));
                tried = true;
            } else if (at == 3 && tried) {
                // Le message continue : c'était l'annonce d'une autre tenue.
                look = before;
                tried = false;
            }
            if (at < digits.length) return;
            at = -1;
            int[] heard = new int[PARTS];
            for (int i = 0; i < PARTS; i++) heard[i] = value(quiet ? i + 1 : i);
            int check = check(heard, list);
            if ((quiet ? value(0) ^ 0xFF : value(PARTS)) != check) return;
            learned.put(check, heard);
            if (!quiet) look = heard;
        }

        /** Vrai si ce code appartient à un message de parties cachées. Il ne compte qu'une fois fini par un repos. */
        private boolean limb(int code, boolean rested) {
            int digit = code == REPEAT && partAt > 0 ? part[partAt - 1] : digit(code);
            if (partAt < 0) {
                if (at >= 0 || !rested || digit < 0) return false;
                partAt = 0;
            }
            if (digit >= 0 && partAt < part.length) {
                part[partAt++] = digit;
                return true;
            }
            int heard = part[0] << 4 | part[1];
            if (code == REST && partAt == part.length && LimbLogic.valid(heard) && LimbLogic.check(heard) == (part[2] << 4 | part[3])) limbs = heard;
            partAt = -1;
            return code != START;
        }

        private int value(int index) {
            return digits[index * 2] << 4 | digits[index * 2 + 1];
        }

        boolean knows(int number) {
            return learned.containsKey(number);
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
