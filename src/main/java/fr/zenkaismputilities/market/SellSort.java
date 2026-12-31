package fr.zenkaismputilities.market;

import fr.zenkaismputilities.menu.SearchLogic;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Search and sort of the sale menu, without anything from the game. */
public final class SellSort {
    private SellSort() {}

    public static final int RECENT = 0, NAME = 1, PRICE = 2, UNIT = 3, STOCK = 4, MODES = 5;

    /** A saved item; index is its place among the rules, the oldest first. */
    record Item(int index, String name, int lot, long price, int available) {}

    /** The rules to show, in order. The received list is not modified. */
    static List<Item> view(List<Item> all, String search, boolean stockOnly, int mode, boolean reversed) {
        String[] words = SearchLogic.fold(search).trim().split("\\s+");
        List<Item> found = new ArrayList<>();
        for (Item item : all) {
            if (stockOnly && item.available() < 1) continue;
            String name = SearchLogic.fold(item.name());
            boolean match = true;
            for (String word : words) match &= name.contains(word);
            if (match) found.add(item);
        }
        Comparator<Item> order = switch (mode) {
            case NAME -> Comparator.comparing(item -> SearchLogic.fold(item.name()));
            case PRICE -> Comparator.comparingLong(Item::price);
            // Cross product: no rounding. 10^15 x 64 fits in a long.
            case UNIT -> (a, b) -> Long.compare(a.price() * b.lot(), b.price() * a.lot());
            case STOCK -> Comparator.comparingInt(Item::available).reversed();
            default -> Comparator.comparingInt(Item::index).reversed();
        };
        if (reversed) order = order.reversed();
        // When equal, the order stays the same in both directions.
        found.sort(order.thenComparing(item -> SearchLogic.fold(item.name())).thenComparingInt(Item::lot)
                .thenComparingInt(Item::index));
        return found;
    }

    /** Direction of the arrow: true when small values (or A, or the oldest) are at the top. */
    static boolean ascending(int mode, boolean reversed) {
        return (mode == NAME || mode == PRICE || mode == UNIT) != reversed;
    }

    /** Without accents or capitals: "epee" finds "Épée". */
    /** "8.00M", "11.50M" as on the market, when exact, otherwise the whole price: a price is never rounded. */
    static String brief(long price) {
        long unit = 1_000_000_000_000L;
        for (String letter : new String[]{"T", "B", "M", "K"}) {
            if (price >= unit && price % (unit / 100) == 0) {
                return String.format(Locale.ROOT, "%d.%02d%s", price / unit, price % unit / (unit / 100), letter);
            }
            if (price >= unit) break;
            unit /= 1000;
        }
        return SellLogic.format(price);
    }
}
