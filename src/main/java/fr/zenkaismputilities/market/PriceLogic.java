package fr.zenkaismputilities.market;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Pure decisions, without Minecraft: the usual price of an item, from the listings the player has seen. */
final class PriceLogic {
    private PriceLogic() {}

    /** Listings kept for each item, and the days after which one no longer counts: prices move. */
    static final int KEPT = 24, DAYS = 21;
    /** Fewer listings than this say nothing about the price; a bargain needs more, it is an advice. */
    static final int ENOUGH = 3, SURE = 5;
    /** From this discount on, a listing is worth a word in the chat. */
    static final int BARGAIN = 25;

    /** One listing. unit: price of a single item. seller: only a number, no name is written on the disk. */
    static final class Seen {
        long unit;
        int seller, day;

        Seen() {}

        Seen(long unit, int seller, int day) {
            this.unit = unit;
            this.seller = seller;
            this.day = day;
        }
    }

    /** usual: the middle price. low and high: the cheapest and the dearest seen. */
    record Usual(long usual, long low, long high, int count) {}

    /**
     * Adds a listing. The same seller asking the same price again is the same listing: only its day changes. False when nothing
     * changed.
     */
    static boolean add(List<Seen> list, long unit, int seller, int day) {
        if (unit < 1) return false;
        for (int i = 0; i < list.size(); i++) {
            Seen seen = list.get(i);
            if (seen.unit != unit || seen.seller != seller) continue;
            if (seen.day >= day) return false;
            list.remove(i);
            break;
        }
        list.add(new Seen(unit, seller, day));
        while (list.size() > KEPT) list.remove(0);
        return true;
    }

    static void clean(List<Seen> list, int today) {
        list.removeIf(seen -> seen == null || seen.unit < 1 || seen.day < today - DAYS || seen.day > today + 1);
    }

    /**
     * Null when too few listings are known. One seller counts once, with their last price: a single player listing twenty times would
     * otherwise set the price alone.
     */
    static Usual usual(List<Seen> list, int today) {
        List<Integer> sellers = new ArrayList<>();
        long[] prices = new long[list.size()];
        int count = 0;
        for (int i = list.size() - 1; i >= 0; i--) {
            Seen seen = list.get(i);
            if (seen.day < today - DAYS || sellers.contains(seen.seller)) continue;
            sellers.add(seen.seller);
            prices[count++] = seen.unit;
        }
        if (count < ENOUGH) return null;
        prices = Arrays.copyOf(prices, count);
        Arrays.sort(prices);
        long middle = prices[count / 2];
        if (count % 2 == 0) middle = prices[count / 2 - 1] + (middle - prices[count / 2 - 1]) / 2;
        return new Usual(middle, prices[0], prices[count - 1], count);
    }

    /** Discount in percent, 0 when it is not worth a word. A price ten times too low is most often another item with the same name. */
    static int bargain(Usual usual, long unit) {
        if (usual == null || usual.count < SURE || unit < 1 || unit >= usual.usual) return 0;
        int cut = (int) Math.round(100 - 100.0 * unit / usual.usual);
        return cut >= BARGAIN && cut <= 95 ? cut : 0;
    }

    /** Three significant digits: "12.4M". A middle price is an estimate, its last digits mean nothing. */
    static String about(long price) {
        long unit = 1;
        while (price / unit >= 1000) unit *= 10;
        return BuyLogic.brief(Math.round((double) price / unit) * unit);
    }

    /** A stack worth more than a long can hold stays at the highest value. */
    static long times(long unit, int count) {
        return unit > Long.MAX_VALUE / Math.max(1, count) ? Long.MAX_VALUE : unit * count;
    }
}
