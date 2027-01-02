package fr.zenkaismputilities.market;

import fr.zenkaismputilities.chat.ChatLogic;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure decisions, without Minecraft: sale announcements of the chat, colours of their item, repetitions and alerts. */
public final class MarketLogic {
    private MarketLogic() {}

    /** Beyond this, a repeated message is displayed again. */
    static final long REPEAT_MS = 30_000;
    /** Start of a rule that targets all names containing a word, instead of an exact name. */
    static final String ANY = "~";
    public static final int MAX_NAME = 80;

    /** from and to: place of the name in the received line, colour codes included. */
    public record Listing(String seller, int count, String item, long price, int from, int to) {
        /** Price of a single item, rounded up: never announced lower than it is. */
        long unit() {
            return MarketLogic.unit(price, count);
        }
    }

    static long unit(long price, int count) {
        return price / count + (price % count == 0 ? 0 : 1);
    }

    private static final String CODE = "(?:\u00a7.)*";
    private static final Pattern LINE = Pattern.compile(CODE + "(?:\\S{1,3} )?" + CODE + "([.\\w]{2,16}) " + CODE + "listed " + CODE
            + "(\\d{1,6})x (.+?) " + CODE + "for " + CODE + "\\$([\\d,]{1,40}) " + CODE + "on the market!(?: \\S{1,3})?");

    /** The announcement read in the line, or null when it is not one. */
    public static Listing read(String line) {
        if (!line.contains("listed ")) return null;
        Matcher m = LINE.matcher(line);
        if (!m.matches()) return null;
        int count = Integer.parseInt(m.group(2));
        String digits = m.group(4).replace(",", "");
        if (count < 1 || digits.isEmpty()) return null;
        BigInteger price = new BigInteger(digits);
        return new Listing(m.group(1), count, m.group(3), price.bitLength() > 62 ? Long.MAX_VALUE : price.longValue(),
                m.start(3), m.end(3));
    }

    // ------------------------------------------------------------------ colours

    private static final String DUNGEON_KEY = " Dungeon Key";
    /** Colours of the dungeons, those of the server announcement "opened the ... Dungeon". */
    private static final Map<String, String> DUNGEONS = Map.of("Red Ribbon", "\u00a7c\u00a7l", "Saiyan", "\u00a7c\u00a7l", "Namek", "\u00a7d\u00a7l",
            "Movies", "\u00a76\u00a7l", "Buu", "\u00a75\u00a7l", "Android+Cell", "\u00a72\u00a7l", "Nostalgia", "\u00a7e\u00a7l",
            "GT", "\u00a74\u00a7l",
            "Daima", "\u00a75\u00a7l");

    /** Game names written with colours: the name as the server announces it (without the § sign), and the real one. */
    static final class Names {
        private final Map<String, String> full = new HashMap<>();
        /** Names long enough to be cut by the server: without colours, then the real one. */
        private final Map<String, String> cut = new HashMap<>();
        private static final int LONG = 30;

        /** Whole name of a cut announcement, when a single game name starts this way; otherwise the received name. */
        String whole(String item) {
            String start = ChatLogic.plain(item);
            if (!start.endsWith("\u2026")) return item;
            start = start.substring(0, start.length() - 1).stripTrailing();
            if (start.length() < LONG) return item;
            String found = null;
            for (Map.Entry<String, String> name : cut.entrySet()) {
                if (!name.getKey().startsWith(start)) continue;
                if (found != null) return item;
                found = name.getValue();
            }
            return found == null ? item : found;
        }

        void add(String name) {
            String plain = ChatLogic.plain(name);
            if (plain.length() >= LONG) cut.putIfAbsent(plain, name);
            if (name.indexOf('\u00a7') >= 0) full.putIfAbsent(name.replace("\u00a7", ""), name);
        }

        /** Name without any code, and the same with the colours the player sees on the item. */
        private final Map<String, String> tints = new ConcurrentHashMap<>();

        /** colored: the name with its colours. True when it was not known. */
        boolean tint(String colored) {
            String plain = ChatLogic.plain(colored);
            return !plain.isBlank() && !plain.equals(colored) && tints.putIfAbsent(plain, colored) == null;
        }

        /** The server often sends the name without any colour, above all for dungeon keys; otherwise the received name. */
        private String tinted(String item) {
            String known = tints.get(item);
            if (known != null) return known;
            String dungeon = item.endsWith(DUNGEON_KEY) ? DUNGEONS.get(item.substring(0, item.length() - DUNGEON_KEY.length())) : null;
            return dungeon == null ? item : dungeon + item;
        }

        /** The real name, cut at the same place as the announcement when it was cut; null when not known. */
        private String find(String item) {
            String exact = full.get(item);
            if (exact != null || !item.endsWith("\u2026")) return exact;
            String start = item.substring(0, item.length() - 1).stripTrailing();
            if (start.length() < 8) return null;
            for (Map.Entry<String, String> name : full.entrySet()) {
                if (!name.getKey().startsWith(start)) continue;
                StringBuilder out = new StringBuilder();
                int read = 0;
                for (char c : name.getValue().toCharArray()) {
                    if (read == start.length()) break;
                    out.append(c);
                    if (c != '\u00a7') read++;
                }
                return out.append('\u2026').toString();
            }
            return null;
        }
    }

    /** 1 to 3 codes stuck to a word that starts with a capital or a symbol; a single digit, otherwise it is a quantity. */
    private static final Pattern WORD =
            Pattern.compile("([0-9a-f]?[k-or]{0,2}|r[0-9a-f]?)(?=[A-Z][A-Za-z'\u2019]|[\\[(\u00ab\u00bb\u2605\u2606\u2726\u2727])");
    /** "7…": the name was cut right after some codes. */
    private static final Pattern CUT = Pattern.compile("[0-9a-f]?[k-or]{0,2}(?=\u2026)");
    private static final Pattern START = Pattern.compile("[a-f](?=\\d{1,3}x )|[0-9][lo](?= [A-Z])");
    /** "(1Star)": a real digit. */
    private static final Pattern STAR = Pattern.compile("\\dStar");
    /** End of colour stuck to a word: "(RESf)", "Zf-e". */
    private static final Pattern END = Pattern.compile("[a-fr](?=[)\\-])");

    /**
     * The server removes the § sign from names but leaves the letter after it: "dlCharge Crate V reKey". Returns the name with its real
     * colours. A name written by a player (lower case, quantities) stays as is.
     */
    static String paint(String item, Names names) {
        if (item.indexOf('\u00a7') >= 0) return item;
        String known = names.find(item);
        if (known != null) return clear(known);
        StringBuilder out = new StringBuilder();
        boolean colored = false;
        for (int i = 0; i < item.length(); ) {
            int codes = codes(item, i, colored);
            for (int k = 0; k < codes; k++) out.append('\u00a7').append(item.charAt(i + k));
            colored |= codes > 0;
            i += codes;
            if (i < item.length()) out.append(item.charAt(i++));
        }
        return clear(colored ? out.toString() : names.tinted(item));
    }

    /** Without the effect that scrambles letters: the name must stay readable. */
    private static String clear(String name) {
        return name.replace("\u00a7k", "");
    }

    /** Number of colour codes written at this place. */
    private static int codes(String item, int i, boolean colored) {
        char before = i == 0 ? ' ' : item.charAt(i - 1);
        if (colored && Character.isUpperCase(before)) return length(END, item, i);
        if (Character.isLetterOrDigit(before) || before == '\'' || before == '\u2019' || before == '+') return 0;
        if (length(STAR, item, i) > 0) return 0;
        int word = length(WORD, item, i);
        if (word > 0) return word;
        if (i == 0) return length(START, item, i);
        if (!colored) return 0;
        // Frame of the orbs: "8l[7»8l]e ORB:f Name".
        if (before == ']' && item.startsWith("e ORB", i) || before == ':' && item.startsWith("f ", i)) return 1;
        if (before == '\u00ab' || before == '\u00bb') return item.startsWith("8l]", i) ? 2 : length(CUT, item, i);
        return before == '[' || before == ' ' ? length(CUT, item, i) : 0;
    }

    private static int length(Pattern pattern, String item, int i) {
        Matcher m = pattern.matcher(item).region(i, item.length()).useTransparentBounds(true);
        return m.lookingAt() ? m.end() - i : 0;
    }

    // ------------------------------------------------------------------ player's choice

    private static final Pattern ORB =
            Pattern.compile("^(?:\u00a7.)*\\[(?:\u00a7.)*\u00bb.*?ORB:(?:\u00a7.)* ?(.+?)(?: (?:\u00a7.)*\\[.*| ?\u2026)?$");

    /** Name to show in the lists: whole when it was cut, and without the orb frame. */
    static String listed(String painted, Names names) {
        Matcher orb = ORB.matcher(painted);
        return orb.matches() ? "\u00a7eORB:\u00a7f " + orb.group(1) : names.whole(painted);
    }

    /** True for a key without details whose whole name is known: "Dungeon Key" against "GT Dungeon Key". Two names from key(). */
    static boolean vague(String generic, String name) {
        return generic.endsWith(" key") && name.endsWith(' ' + generic);
    }

    /** Name used to compare: without colours, in lower case. */
    static String key(String name) {
        return ChatLogic.plain(name).trim().toLowerCase(Locale.ROOT);
    }

    static boolean matches(String rule, String item) {
        String wanted = key(rule), key = key(item);
        if (wanted.startsWith(ANY)) return wanted.length() > 1 && key.contains(wanted.substring(1));
        // A cut announcement applies to all names that start the same way.
        return key.equals(wanted) || key.endsWith("\u2026") && key.length() > 9
                && wanted.startsWith(key.substring(0, key.length() - 1).stripTrailing());
    }

    static boolean matches(List<String> rules, String item) {
        for (String rule : rules) if (matches(rule, item)) return true;
        return false;
    }

    /** ALL: everything is shown. HIDE: except the list. ONLY: only the list. */
    public static final int ALL = 0, HIDE = 1, ONLY = 2, MODES = 3;

    static boolean shown(int mode, List<String> rules, String item) {
        return mode == ALL || matches(rules, item) == (mode == ONLY);
    }

    // ------------------------------------------------------------------ repetitions

    /** A displayed announcement, and how many times it came back. */
    static final class Repeat {
        private long since;
        int times;
        /** Lowest unit price already signalled by a sound. */
        long rung = Long.MAX_VALUE;
        /** Chat line that carries the counter (ListingBook). */
        Object line;

        private Repeat(long since) {
            this.since = since;
        }

        /** The line has just been added to the chat: the delay starts from there. */
        void shown(Object line, long now) {
            this.line = line;
            since = now;
            times = 1;
        }
    }

    /** Announcements of the last thirty seconds, by seller and by item. */
    static final class Repeats {
        private final Map<String, Repeat> recent = new HashMap<>();

        /** line is null when no recent line already carries this announcement. */
        Repeat add(Listing listing, String item, long now) {
            recent.values().removeIf(r -> now - r.since >= REPEAT_MS || now < r.since);
            return recent.computeIfAbsent(listing.seller().toLowerCase(Locale.ROOT) + ' ' + key(item), k -> new Repeat(now));
        }

        boolean shows(Object line) {
            for (Repeat r : recent.values()) if (r.line == line) return true;
            return false;
        }
    }
}
