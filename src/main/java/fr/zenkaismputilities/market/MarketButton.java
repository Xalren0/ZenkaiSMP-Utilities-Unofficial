package fr.zenkaismputilities.market;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** "Auto sell" button in the server auction house (/ah), to find our menu without looking for it. */
public final class MarketButton {
    private MarketButton() {}

    /** Modpack screen, targeted by name: if it changes, the button disappears and nothing else breaks. */
    static final String MARKET = "com.nonopichy.yggdrasilremake.client.market.MarketScreen";
    /** Width of the title plate, in the middle of the banner. */
    private static final int PLATE = 130;

    /** Place of the market: same computations as the server screen. */
    static int width(Screen screen) {
        return Math.min(460, Math.max(240, screen.width - 40));
    }

    static int left(Screen screen) {
        return (screen.width - width(screen)) / 2;
    }

    static int top(Screen screen) {
        return (screen.height - Math.min(295, Math.max(160, screen.height - 64))) / 2 + 6;
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!Settings.get().market.marketButton || !screen.getClass().getName().equals(MARKET)) return;
        // The orange banner, to the left of the title, has no button.
        int w = width(screen), x = left(screen), y = top(screen);
        String label = L.t("Auto sell");
        int bw = Math.min(Ui.width(label) + 30, (w - PLATE) / 2 - 6);
        event.addListener(new Market.Button(x + 2, y - 16, bw, 16, () -> label,
                () -> screen.getMinecraft().setScreen(new SellScreen(true))).icon("minecraft:gold_ingot").tip(L.t(
                "Sells several items in a row at your saved prices. Added by %s.").formatted(ZenkaiSMPUtilities.NAME)));
    }
}
