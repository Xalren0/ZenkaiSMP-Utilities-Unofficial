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

    static List<ItemStack> shown(Screen screen) {
        if (broken || !screen.getClass().getName().equals(PACKAGE + "MarketScreen")) return List.of();
        try {
            List<ItemStack> stacks = new ArrayList<>();
            for (Object listing : (List<?>) Class.forName(PACKAGE + "MarketClientData").getField("listings").get(null)) {
                stacks.add((ItemStack) listing.getClass().getMethod("stack").invoke(listing));
            }
            return stacks;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.info("Auction house of ZenkaiExtra changed, item colors are not learned from it", e);
            return List.of();
        }
    }
}
