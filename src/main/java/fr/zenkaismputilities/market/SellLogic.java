package fr.zenkaismputilities.market;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Computations of the automatic sale, without anything from the game. */
public final class SellLogic {
    private SellLogic() {}

    public static final long MAX_PRICE = 1_000_000_000_000_000L;

    private static final Pattern PRICE = Pattern.compile("(\\d+(?:\\.\\d+)?)([kmbt]?)");

    /** "8M", "11,5m", "500k", "8 000 000". Returns -1 at the slightest doubt. */
    public static long parsePrice(String text) {
        if (text == null) return -1;
        String s = text.trim().toLowerCase(Locale.ROOT).replace(" ", "").replace("\u00a0", "")
                .replace("_", "").replace("$", "");
        // "8,000,000" or "8.000.000": thousands separators.
        if (s.matches("\\d{1,3}(,\\d{3}){2,}") || s.matches("\\d{1,3}(\\.\\d{3}){2,}")) {
            s = s.replace(",", "").replace(".", "");
        }
        // "8,000" or "8.000": eight thousand or eight? Refused.
        if (s.matches("\\d{1,3}[.,]\\d{3}")) return -1;
        s = s.replace(',', '.');
        Matcher m = PRICE.matcher(s);
        if (s.length() > 24 || !m.matches()) return -1;
        int zeros = switch (m.group(2)) {
            case "k" -> 3;
            case "m" -> 6;
            case "b" -> 9;
            case "t" -> 12;
            default -> 0;
        };
        try {
            long value = new BigDecimal(m.group(1)).movePointRight(zeros).longValueExact();
            return value > 0 && value <= MAX_PRICE ? value : -1;
        } catch (ArithmeticException e) {
            return -1;
        }
    }

    /** Items still to take out of a vault so that the inventory holds as many whole lots as possible. held: already there. */
    static int missing(int held, int inside, int lot) {
        return Math.max(0, (held + inside) / lot * lot - held);
    }

    /** 8000000 becomes "8 000 000": the zeros can be counted at a glance. */
    static String format(long price) {
        String digits = Long.toString(price);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) out.append(' ');
            out.append(digits.charAt(i));
        }
        return out.toString();
    }
}
