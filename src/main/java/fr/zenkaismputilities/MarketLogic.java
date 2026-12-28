package fr.zenkaismputilities;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Décisions pures, sans Minecraft : annonces de mise en vente du chat, couleurs de leur objet, répétitions et alertes. */
final class MarketLogic {
    private MarketLogic() {}

    /** Au-delà, un message répété s'affiche de nouveau. */
    static final long REPEAT_MS = 30_000;
    /** Début d'une règle qui vise tous les noms contenant un mot, au lieu d'un nom exact. */
    static final String ANY = "~";
    static final int MAX_NAME = 80;

    /** from et to : place du nom dans la ligne reçue, codes couleur compris. */
    record Listing(String seller, int count, String item, long price, int from, int to) {
        /** Prix d'un seul objet, arrondi vers le haut : jamais annoncé plus bas qu'il n'est. */
        long unit() {
            return price / count + (price % count == 0 ? 0 : 1);
        }
    }

    private static final String CODE = "(?:\u00a7.)*";
    private static final Pattern LINE = Pattern.compile(CODE + "(?:\\S{1,3} )?" + CODE + "([.\\w]{2,16}) " + CODE + "listed " + CODE
            + "(\\d{1,6})x (.+?) " + CODE + "for " + CODE + "\\$([\\d,]{1,40}) " + CODE + "on the market!(?: \\S{1,3})?");

    /** L'annonce lue dans la ligne, ou null si ce n'en est pas une. */
    static Listing read(String line) {
        if (!line.contains("listed ")) return null;
        Matcher m = LINE.matcher(line);
        if (!m.matches()) return null;
        int count = Integer.parseInt(m.group(2));
        String digits = m.group(4).replace(",", "");
        if (count < 1 || digits.isEmpty()) return null;
        BigInteger price = new BigInteger(digits);
        return new Listing(m.group(1), count, m.group(3), price.bitLength() > 62 ? Long.MAX_VALUE : price.longValue(), m.start(3), m.end(3));
    }

    // ------------------------------------------------------------------ couleurs

    private static final String DUNGEON_KEY = " Dungeon Key";
    /** Couleurs des donjons, celles de l'annonce « opened the ... Dungeon » du serveur. */
    private static final Map<String, String> DUNGEONS = Map.of("Red Ribbon", "\u00a7c\u00a7l", "Saiyan", "\u00a7c\u00a7l", "Namek", "\u00a7d\u00a7l",
            "Movies", "\u00a76\u00a7l", "Buu", "\u00a75\u00a7l", "Android+Cell", "\u00a72\u00a7l", "Nostalgia", "\u00a7e\u00a7l", "GT", "\u00a74\u00a7l",
            "Daima", "\u00a75\u00a7l");

    /** Noms du jeu écrits avec des couleurs : le nom tel que le serveur l'annonce (sans le signe §), et le vrai. */
    static final class Names {
        private final Map<String, String> full = new HashMap<>();
        /** Noms assez longs pour être coupés par le serveur : sans couleurs, puis le vrai. */
        private final Map<String, String> cut = new HashMap<>();
        private static final int LONG = 30;

        /** Nom entier d'une annonce coupée, si un seul nom du jeu commence ainsi ; sinon le nom reçu. */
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

        /** Nom sans aucun code, et le même avec les couleurs que le joueur voit sur l'objet. */
        private final Map<String, String> tints = new ConcurrentHashMap<>();

        /** colored : le nom avec ses couleurs. Vrai s'il n'était pas connu. */
        boolean tint(String colored) {
            String plain = ChatLogic.plain(colored);
            return !plain.isBlank() && !plain.equals(colored) && tints.putIfAbsent(plain, colored) == null;
        }

        /** Le serveur envoie souvent le nom sans aucune couleur, surtout celui des clés de donjon ; sinon le nom reçu. */
        private String tinted(String item) {
            String known = tints.get(item);
            if (known != null) return known;
            String dungeon = item.endsWith(DUNGEON_KEY) ? DUNGEONS.get(item.substring(0, item.length() - DUNGEON_KEY.length())) : null;
            return dungeon == null ? item : dungeon + item;
        }

        /** Le vrai nom, coupé au même endroit que l'annonce si elle l'était ; null s'il n'est pas connu. */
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

    /** 1 à 3 codes collés à un mot qui commence par une majuscule ou un symbole ; un seul chiffre, sinon c'est une quantité. */
    private static final Pattern WORD = Pattern.compile("([0-9a-f]?[k-or]{0,2}|r[0-9a-f]?)(?=[A-Z][A-Za-z'\u2019]|[\\[(\u00ab\u00bb\u2605\u2606\u2726\u2727])");
    /** « 7…» : le nom a été coupé juste après des codes. */
    private static final Pattern CUT = Pattern.compile("[0-9a-f]?[k-or]{0,2}(?=\u2026)");
    private static final Pattern START = Pattern.compile("[a-f](?=\\d{1,3}x )|[0-9][lo](?= [A-Z])");
    /** « (1Star) » : un vrai chiffre. */
    private static final Pattern STAR = Pattern.compile("\\dStar");
    /** Fin de couleur collée à un mot : « (RESf) », « Zf-e ». */
    private static final Pattern END = Pattern.compile("[a-fr](?=[)\\-])");

    /**
     * Le serveur retire le signe § des noms mais laisse la lettre qui le suit : « dlCharge Crate V reKey ». Rend le nom avec
     * ses vraies couleurs. Un nom écrit par un joueur (minuscules, quantités) reste tel quel.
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

    /** Sans l'effet qui brouille les lettres : le nom doit rester lisible. */
    private static String clear(String name) {
        return name.replace("\u00a7k", "");
    }

    /** Nombre de codes couleur écrits à cet endroit. */
    private static int codes(String item, int i, boolean colored) {
        char before = i == 0 ? ' ' : item.charAt(i - 1);
        if (colored && Character.isUpperCase(before)) return length(END, item, i);
        if (Character.isLetterOrDigit(before) || before == '\'' || before == '\u2019' || before == '+') return 0;
        if (length(STAR, item, i) > 0) return 0;
        int word = length(WORD, item, i);
        if (word > 0) return word;
        if (i == 0) return length(START, item, i);
        if (!colored) return 0;
        // Cadre des orbes : « 8l[7»8l]e ORB:f Nom ».
        if (before == ']' && item.startsWith("e ORB", i) || before == ':' && item.startsWith("f ", i)) return 1;
        if (before == '\u00ab' || before == '\u00bb') return item.startsWith("8l]", i) ? 2 : length(CUT, item, i);
        return before == '[' || before == ' ' ? length(CUT, item, i) : 0;
    }

    private static int length(Pattern pattern, String item, int i) {
        Matcher m = pattern.matcher(item).region(i, item.length()).useTransparentBounds(true);
        return m.lookingAt() ? m.end() - i : 0;
    }

    // ------------------------------------------------------------------ choix du joueur

    private static final Pattern ORB = Pattern.compile("^(?:\u00a7.)*\\[(?:\u00a7.)*\u00bb.*?ORB:(?:\u00a7.)* ?(.+?)(?: (?:\u00a7.)*\\[.*| ?\u2026)?$");

    /** Nom à montrer dans les listes : entier s'il était coupé, et sans le cadre des orbes. */
    static String listed(String painted, Names names) {
        Matcher orb = ORB.matcher(painted);
        return orb.matches() ? "\u00a7eORB:\u00a7f " + orb.group(1) : names.whole(painted);
    }

    /** Vrai pour une clé sans précision dont on connaît le nom entier : « Dungeon Key » face à « GT Dungeon Key ». Deux noms de key(). */
    static boolean vague(String generic, String name) {
        return generic.endsWith(" key") && name.endsWith(' ' + generic);
    }

    /** Nom qui sert à comparer : sans couleurs, en minuscules. */
    static String key(String name) {
        return ChatLogic.plain(name).trim().toLowerCase(Locale.ROOT);
    }

    static boolean matches(String rule, String item) {
        String wanted = key(rule), key = key(item);
        if (wanted.startsWith(ANY)) return wanted.length() > 1 && key.contains(wanted.substring(1));
        // Une annonce coupée vaut pour tous les noms qui commencent pareil.
        return key.equals(wanted) || key.endsWith("\u2026") && key.length() > 9 && wanted.startsWith(key.substring(0, key.length() - 1).stripTrailing());
    }

    static boolean matches(List<String> rules, String item) {
        for (String rule : rules) if (matches(rule, item)) return true;
        return false;
    }

    /** ALL : tout est affiché. HIDE : sauf la liste. ONLY : seulement la liste. */
    static final int ALL = 0, HIDE = 1, ONLY = 2, MODES = 3;

    static boolean shown(int mode, List<String> rules, String item) {
        return mode == ALL || matches(rules, item) == (mode == ONLY);
    }

    // ------------------------------------------------------------------ répétitions

    /** Une annonce affichée, et combien de fois elle est revenue. */
    static final class Repeat {
        private long since;
        int times;
        /** Prix unitaire le plus bas déjà signalé par un son. */
        long rung = Long.MAX_VALUE;
        /** Ligne du chat qui porte le compteur (ListingBook). */
        Object line;

        private Repeat(long since) {
            this.since = since;
        }

        /** La ligne vient d'être ajoutée au chat : le délai part de là. */
        void shown(Object line, long now) {
            this.line = line;
            since = now;
            times = 1;
        }
    }

    /** Annonces des trente dernières secondes, par vendeur et par objet. */
    static final class Repeats {
        private final Map<String, Repeat> recent = new HashMap<>();

        /** line est null si aucune ligne récente ne porte déjà cette annonce. */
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
