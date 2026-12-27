package fr.zenkaismputilities;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Calculs de la vente automatique, sans rien du jeu. */
final class SellLogic {
    private SellLogic() {}

    static final long MAX_PRICE = 1_000_000_000_000_000L;

    private static final Pattern PRICE = Pattern.compile("(\\d+(?:\\.\\d+)?)([kmbt]?)");

    /** "8M", "11,5m", "500k", "8 000 000". Retourne -1 au moindre doute. */
    static long parsePrice(String text) {
        if (text == null) return -1;
        String s = text.trim().toLowerCase(Locale.ROOT).replace(" ", "").replace("\u00a0", "")
                .replace("_", "").replace("$", "");
        // "8,000,000" ou "8.000.000" : séparateurs de milliers.
        if (s.matches("\\d{1,3}(,\\d{3}){2,}") || s.matches("\\d{1,3}(\\.\\d{3}){2,}")) {
            s = s.replace(",", "").replace(".", "");
        }
        // "8,000" ou "8.000" : huit mille ou huit ? On refuse.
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

    /** 8000000 devient "8 000 000" : les zéros se comptent d'un coup d'oeil. */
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
