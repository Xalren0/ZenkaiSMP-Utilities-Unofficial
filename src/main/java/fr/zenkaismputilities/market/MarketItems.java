package fr.zenkaismputilities.market;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/** Items shown by the ZenkaiExtra auction house (/ah), read in its memory. Nothing is requested from the server. */
final class MarketItems {
    private MarketItems() {}

    private static final String PACKAGE = "com.nonopichy.yggdrasilremake.client.market.";
    private static boolean broken;

    record Offer(String seller, long price, ItemStack stack) {}

    static List<Offer> shown(Screen screen) {
        if (broken || !screen.getClass().getName().equals(PACKAGE + "MarketScreen")) return List.of();
        try {
            List<Offer> offers = new ArrayList<>();
            for (Object listing : (List<?>) Class.forName(PACKAGE + "MarketClientData").getField("listings").get(null)) {
                Class<?> type = listing.getClass();
                ItemStack stack = (ItemStack) type.getMethod("stack").invoke(listing);
                if (!stack.isEmpty()) offers.add(new Offer((String) type.getMethod("sellerName").invoke(listing),
                        (long) type.getMethod("price").invoke(listing), stack));
            }
            return offers;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.info("Auction house of ZenkaiExtra changed, item colors are not learned from it", e);
            return List.of();
        }
    }
}
