package fr.zenkaismputilities.menu;

import java.util.ArrayList;
import java.util.List;

/** Comparison of version numbers, without anything from the game. */
public final class NewsLogic {
    private NewsLogic() {}

    /** Last official version without a news screen: the one long-time players come from. */
    public static final String FIRST = "1.3";

    public static boolean valid(String version) {
        return version != null && version.matches("\\d{1,6}(\\.\\d{1,6})*");
    }

    /** "1.10" comes after "1.9", and "1.4" equals "1.4.0". */
    public static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    /** The version online on CurseForge before 2.4.1. Versions 2.3.5 to 2.3.8 came out after it, despite their number. */
    static final String CURSE = "2.4";

    /** A larger number already seen (a test build of 2.5): 2.3.7, released afterwards, is still announced. */
    public static String from(String seen, String current) {
        return compare(seen, current) > 0 ? "2.3.6" : seen;
    }

    /** True when this player comes from 2.4: comparing the numbers would hide 2.3.5 to 2.3.8 from them. */
    public static boolean fromCurse(String seen) {
        return compare(seen, CURSE) == 0;
    }

    /** True for a feature that arrived after "seen", up to and including "current". */
    public static boolean isNew(String since, String seen, String current) {
        return compare(since, seen) > 0 && compare(since, current) <= 0;
    }

    /** Piece of text and its colour mark: * _ ^ ~, '(' between parentheses, or space. */
    public record Piece(char mark, String text) {}

    /** Splits a text at its marks. A mark that is never closed remains a plain character. */
    public static List<Piece> pieces(String text) {
        List<Piece> all = new ArrayList<>();
        int from = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean dim = c == '(';
            if (!dim && "*_^~".indexOf(c) < 0) continue;
            int end = text.indexOf(dim ? ')' : c, i + 1);
            if (end < 0) continue;
            if (i > from) all.add(new Piece(' ', text.substring(from, i)));
            all.add(new Piece(c, dim ? text.substring(i, end + 1) : text.substring(i + 1, end)));
            from = end + 1;
            i = end;
        }
        if (from < text.length()) all.add(new Piece(' ', text.substring(from)));
        return all;
    }

    /** The first sentence: older versions only need the essentials. */
    public static String first(String text) {
        int end = text.indexOf(". ");
        return end < 0 ? text : text.substring(0, end + 1);
    }
}
