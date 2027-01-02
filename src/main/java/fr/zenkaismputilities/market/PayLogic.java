package fr.zenkaismputilities.market;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "/pay Name 1.5b" written in full before it leaves, without anything from the game. Real money: a doubt stops the command. */
public final class PayLogic {
    private PayLogic() {}

    /** Result for an amount that could be read in two ways. */
    public static final String REFUSED = "";

    private static final Pattern PAY = Pattern.compile("(?i)pay\\s+(\\S+)\\s+(\\S+)\\s*");
    private static final Pattern SHORT = Pattern.compile("(?i)\\$?\\d[\\d.,_]*[kmbt]");
    /** "1.500m": one and a half million, or 1500 million? */
    private static final Pattern TWICE = Pattern.compile("(?i)\\$?\\d+[.,]\\d{3}[kmbt]");

    /** The command with its amount in digits, null when there is nothing to change, or REFUSED. command: without its slash. */
    public static String full(String command) {
        Matcher pay = PAY.matcher(command);
        if (!pay.matches() || !SHORT.matcher(pay.group(2)).matches()) return null;
        long value = TWICE.matcher(pay.group(2)).matches() ? -1 : SellLogic.parsePrice(pay.group(2));
        return value < 1 ? REFUSED : "pay " + pay.group(1) + " " + value;
    }
}
