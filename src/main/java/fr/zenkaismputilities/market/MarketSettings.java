package fr.zenkaismputilities.market;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sales, purchases and sale announcements. */
public final class MarketSettings extends Section {
    /** Items chosen for the sale announcements, and price alerts. */
    public static final int MAX_LISTINGS = 200;

    /** Wanted price for a single item. item: its name, or "~" and a word for every name that contains it. */
    public static final class PriceAlert {
        public String item;
        public long price;

        public PriceAlert() {}

        public PriceAlert(String item, long price) {
            this.item = item;
            this.price = price;
        }
    }

    /** Sort of the sale menu (SellSort), its direction, and the "in stock" filter. */
    public int sellSort = SellSort.RECENT;
    public boolean sellReversed, sellStockOnly;
    /** Real colours of names, and repetitions grouped on one line with a counter. */
    public boolean listingColors = true, listingRepeats = true;
    /** MarketLogic.ALL, HIDE or ONLY, and the items this choice applies to. */
    public int listingMode;
    public List<String> listingItems = new ArrayList<>();
    /** Sound when an item is listed at the wanted price or less. */
    public boolean listingAlert = true;
    public List<PriceAlert> priceAlerts = new ArrayList<>();
    /** Number of announcements seen for each item: sorts the list, never reset. */
    @Kept
    public Map<String, Integer> listingCounts = new HashMap<>();
    /** Item names seen in game with their colours, which the announcements do not write. */
    @Kept
    public List<String> itemColors = new ArrayList<>();
    /** Usual price in the item tooltips, and the discount of a bargain in the chat (PriceBook). */
    public boolean priceTip = true, priceBargains = true;
    /** /pay Name 10m sent with the whole number. */
    public boolean payShort = true;
    /** Auto sell button in /ah. */
    public boolean marketButton = true;
    /** Confirmation of a market purchase, from this price on. */
    public boolean buyAsk = true;
    public long buyAskFrom = BuyLogic.START;

    @Override
    public void sanitize() {
        buyAskFrom = Math.max(1, Math.min(buyAskFrom, SellLogic.MAX_PRICE));
        sellSort = clamp(sellSort, 0, SellSort.MODES - 1);
        listingMode = clamp(listingMode, 0, MarketLogic.MODES - 1);
        listingItems = listingItems == null ? new ArrayList<>() : new ArrayList<>(listingItems.stream()
                .filter(name -> name != null && !name.isBlank()
                && name.length() <= MarketLogic.MAX_NAME).distinct().limit(MAX_LISTINGS).toList());
        if (itemColors == null) itemColors = new ArrayList<>();
        itemColors.removeIf(name -> name == null || name.isBlank() || name.length() > MarketLogic.MAX_NAME);
        while (itemColors.size() > ListingBook.MAX_SEEN) itemColors.remove(0);
        if (listingCounts == null) listingCounts = new HashMap<>();
        listingCounts.entrySet().removeIf(e -> e.getKey() == null || e.getKey().isBlank() || e.getKey().length() > MarketLogic.MAX_NAME
                || e.getValue() == null || e.getValue() < 1);
        if (priceAlerts == null) priceAlerts = new ArrayList<>();
        priceAlerts.removeIf(a -> a == null || a.item == null || a.item.isBlank() || a.item.length() > MarketLogic.MAX_NAME
                || a.price < 1 || a.price > SellLogic.MAX_PRICE);
        cut(priceAlerts, MAX_LISTINGS);
    }
}
