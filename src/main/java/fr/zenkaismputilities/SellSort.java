package fr.zenkaismputilities;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Recherche et tri du menu de vente, sans rien du jeu. */
final class SellSort {
    private SellSort() {}

    static final int RECENT = 0, NAME = 1, PRICE = 2, UNIT = 3, STOCK = 4, MODES = 5;

    /** Un objet consigné ; index est sa place dans les consignes, le plus ancien d'abord. */
    record Item(int index, String name, int lot, long price, int available) {}

    /** Les consignes à montrer, dans l'ordre. La liste reçue n'est pas modifiée. */
    static List<Item> view(List<Item> all, String search, boolean stockOnly, int mode, boolean reversed) {
        String[] words = fold(search).trim().split("\\s+");
        List<Item> found = new ArrayList<>();
        for (Item item : all) {
            if (stockOnly && item.available() < 1) continue;
            String name = fold(item.name());
            boolean match = true;
            for (String word : words) match &= name.contains(word);
            if (match) found.add(item);
        }
        Comparator<Item> order = switch (mode) {
            case NAME -> Comparator.comparing(item -> fold(item.name()));
            case PRICE -> Comparator.comparingLong(Item::price);
            // Produit en croix : pas d'arrondi. 10^15 x 64 tient dans un long.
            case UNIT -> (a, b) -> Long.compare(a.price() * b.lot(), b.price() * a.lot());
            case STOCK -> Comparator.comparingInt(Item::available).reversed();
            default -> Comparator.comparingInt(Item::index).reversed();
        };
        if (reversed) order = order.reversed();
        // À égalité, l'ordre reste le même dans les deux sens.
        found.sort(order.thenComparing(item -> fold(item.name())).thenComparingInt(Item::lot)
                .thenComparingInt(Item::index));
        return found;
    }

    /** Sens de la flèche : vrai si les petites valeurs (ou A, ou les anciens) sont en haut. */
    static boolean ascending(int mode, boolean reversed) {
        return (mode == NAME || mode == PRICE || mode == UNIT) != reversed;
    }

    /** Sans accents ni majuscules : "epee" trouve "Épée". */
    private static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** "8.00M", "11.50M" comme au marché, si c'est exact, sinon le prix entier : jamais d'arrondi sur un prix. */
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
