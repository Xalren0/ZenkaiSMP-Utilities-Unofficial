package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.item.Senzuwarma;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Skin per armour piece: unlocking, and message sent one code at a time to the other players of the mod. */
public final class LookLogic {
    private LookLogic() {}

    public static final int PARTS = 4;
    /** An outfit kept for less than this may only be borrowed. */
    static final long HOLD = 180_000;

    // ------------------------------------------------------------------ message

    /** Codes left free by whole outfits, which are read alone. */
    static final int[] DIGITS = {10, 11, 12, 13, 14, 15, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26};
    static final int REPEAT = 27;
    private static final int START = 28;
    /** At rest, says that pieces are chosen. */
    static final int REST = 29;

    /** True for any code that says "pieces are chosen", during the message or at rest. */
    static boolean speaks(int code) {
        return code == REPEAT || code == START || code == REST || digit(code) >= 0;
    }

    static int digit(int code) {
        return Arrays.binarySearch(DIGITS, code);
    }

    /** list: hash of the outfit list; two different lists do not understand each other, and nothing changes. */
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

    /** look: feet, legs, chest, head; from 0 (nothing) to 255. Two codes in a row are always different. */
    static int[] encode(int[] look, int list) {
        int[] codes = new int[PARTS * 2 + 3];
        codes[0] = START;
        return digits(codes, 1, look[0], look[1], look[2], look[3], check(look, list));
    }

    /** Outfit learnt ahead without being shown, to wear it later in three codes. An older version of the mod only hears "at rest". */
    static int[] announce(int[] look, int list) {
        int[] codes = new int[PARTS * 2 + 4];
        codes[0] = REST;
        codes[1] = REPEAT;
        return digits(codes, 2, check(look, list) ^ 0xFF, look[0], look[1], look[2], look[3]);
    }

    /** Wear an outfit already learnt, to be said from rest. */
    static int[] select(int[] look, int list) {
        int[] codes = new int[4];
        codes[0] = REST;
        codes[1] = REPEAT;
        return digits(codes, 2, check(look, list));
    }

    /** Number under which an outfit is learnt. */
    static int number(int[] look, int list) {
        return check(look, list);
    }

    /** True when this outfit can be learnt: its announcement must not look like another one already learnt. */
    static boolean clear(int number, Set<Integer> learned) {
        return !learned.contains(number) && !learned.contains(number ^ 0xFF);
    }

    /** Hidden body parts. */
    static int[] limbs(int value) {
        return small(value);
    }

    /** Choices that follow the player (Traits), in the values that body parts leave free. */
    static int[] traits(int value) {
        return small(Traits.VALUES | value);
    }

    /** Senzu chosen by this player (Senzuwarma), between the body parts and the choices. 2.7 ignores it. */
    static int[] senzuwarma(int pick) {
        return small(LimbLogic.VALUES + pick);
    }

    /** Values between the Senzuwarma and the choices, for the body shown over the form. */
    static final int FORMS = 87, FORM_COUNT = Traits.VALUES - FORMS;

    /** Body shown over the form (FormLook); one too far in the list to be said counts as the real form. */
    static int[] form(int number) {
        return small(FORMS + (number < FORM_COUNT ? number : 0));
    }

    /** Kept apart from the other bytes by its check: an older version of the mod ignores it. */
    private static final int EMOTE = 0x5A;

    /** Emote launched now (EmotePlay), 0 to stop. */
    static int[] emote(int said) {
        return small(said, EMOTE);
    }

    private static final int STANCE = 0xA5;

    /** Pose held at rest (Stance), 0 for the normal one. */
    static int[] stance(int id) {
        return small(id, STANCE);
    }

    /** One byte and its check: four digits between two rests. An older version of the mod hears nothing in it. */
    private static int[] small(int value) {
        return small(value, 0);
    }

    private static int[] small(int value, int kind) {
        int[] codes = new int[6];
        codes[0] = codes[5] = REST;
        int check = LimbLogic.check(value) ^ kind;
        int[] all = {value >> 4, value & 15, check >> 4, check & 15};
        for (int i = 0; i < 4; i++) codes[i + 1] = i > 0 && DIGITS[all[i]] == codes[i] ? REPEAT : DIGITS[all[i]];
        return codes;
    }

    /** What a player said. A lost code makes the message wrong: it is forgotten, the previous one stays. */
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
        /** Hidden body parts, and choices that follow the player. */
        int limbs, traits;
        /** Look of their Senzu; 0, the plain one, as long as they said nothing. */
        int senzuwarma;
        /** Body shown over their form (FormLook); 0, the real one. */
        int form;
        /** Emote they launched last, as it was said; 0 once stopped. */
        int emote;
        /** Pose they hold at rest (Stance); 0, the normal one. */
        int stance;

        void hear(int code, int list) {
            if (code == last) return;
            boolean rested = last == REST;
            last = code;
            if (body(code, rested)) return;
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
                // The message goes on: it was the announcement of another outfit.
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

        /** True when this code belongs to a one-byte message. It only counts once ended by a rest. */
        private boolean body(int code, boolean rested) {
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
            int check = code == REST && partAt == part.length ? LimbLogic.check(heard) ^ (part[2] << 4 | part[3]) : -1;
            if (check == EMOTE) emote = heard;
            else if (check == STANCE) stance = heard;
            else if (check == 0) {
                if (LimbLogic.valid(heard)) limbs = heard;
                else if (heard >= Traits.VALUES) traits = heard - Traits.VALUES;
                else if (heard >= FORMS) form = heard - FORMS;
                else if (heard < LimbLogic.VALUES + Senzuwarma.COUNT) senzuwarma = heard - LimbLogic.VALUES;
            }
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

    // ------------------------------------------------------------------ unlocking

    /** Since when each piece has been worn or stored by the player. */
    static final class Held {
        private final Map<String, Long> since = new HashMap<>();

        /** own: worn or stored; carried: in the inventory, the wait goes on without starting. Returns those to unlock. */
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

    /** Whole outfit bought at the gemshop, or null. */
    static String gems(String line) {
        Matcher found = GEMS.matcher(line);
        return found.matches() ? found.group(1).strip() : null;
    }

    /** Item bought at the auction house, or null. */
    static String market(String line) {
        Matcher found = MARKET.matcher(line);
        return found.matches() ? found.group(1).strip() : null;
    }

    public static String key(String set, int part) {
        return set + "#" + part;
    }

    /** Slot of this piece in the presets. */
    public static String slot(int part) {
        return "armor" + part;
    }

    public static final List<String> SLOTS = List.of(slot(0), slot(1), slot(2), slot(3));
}
