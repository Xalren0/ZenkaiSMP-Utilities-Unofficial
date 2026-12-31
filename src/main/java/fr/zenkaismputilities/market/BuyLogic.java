package fr.zenkaismputilities.market;

/** Market purchase confirmation: slider steps and short writing of prices, without anything from the game. */
public final class BuyLogic {
    private BuyLogic() {}

    public static final long START = 100_000_000L;
    private static final String UNITS = "KMBT";
    private static final int[] MARKS = {1, 2, 5};
    /** From 1K to 1T, through 2 and 5: server prices go from a few thousand to billions. */
    public static final int LAST = 27;

    public static long step(int index) {
        int at = Math.max(0, Math.min(LAST, index));
        long value = 1_000L * MARKS[at % 3];
        for (int i = at / 3; i > 0; i--) value *= 10;
        return value;
    }

    /** Closest step to an amount written by hand. */
    public static int index(long price) {
        int best = 0;
        double wanted = Math.log(Math.max(1, price));
        for (int i = 1; i <= LAST; i++) if (Math.abs(Math.log(step(i)) - wanted) < Math.abs(Math.log(step(best)) - wanted)) best = i;
        return best;
    }

    /** 100000000 becomes "100M", 1500000000 "1.5B". An amount that cannot be written short keeps all its digits. */
    public static String brief(long price) {
        long unit = 1_000_000_000_000L;
        for (int i = UNITS.length() - 1; i >= 0; i--, unit /= 1000) {
            if (price < unit) continue;
            long cents = unit / 100;
            if (price % cents != 0) break;
            long parts = price / cents % 100;
            String tail = parts == 0 ? "" : parts % 10 == 0 ? "." + parts / 10 : parts < 10 ? ".0" + parts : "." + parts;
            return price / unit + tail + UNITS.charAt(i);
        }
        return SellLogic.format(price);
    }

    /** price below 1: unreadable, so we ask. */
    static boolean asks(boolean on, long price, long from) {
        return on && (price < 1 || price >= from);
    }
}
