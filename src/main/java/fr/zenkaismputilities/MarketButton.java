package fr.zenkaismputilities;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Bouton « Vente auto » dans l'hôtel des ventes du serveur (/ah), pour trouver notre menu sans le chercher. */
public final class MarketButton {
    private MarketButton() {}

    /** Écran du modpack, visé par son nom : s'il change, le bouton disparaît et rien d'autre ne casse. */
    static final String MARKET = "com.nonopichy.yggdrasilremake.client.market.MarketScreen";
    /** Largeur de la plaque du titre, au milieu du bandeau. */
    private static final int PLATE = 130;

    /** Place du marché : mêmes calculs que l'écran du serveur. */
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
        if (!Settings.get().marketButton || !screen.getClass().getName().equals(MARKET)) return;
        // Le bandeau orange, à gauche du titre, n'a aucun bouton.
        int w = width(screen), x = left(screen), y = top(screen);
        String label = L.t("Auto sell", "Vente auto");
        int bw = Math.min(Ui.width(label) + 30, (w - PLATE) / 2 - 6);
        event.addListener(new Market.Button(x + 2, y - 16, bw, 16, () -> label,
                () -> screen.getMinecraft().setScreen(new SellScreen(true))).icon("minecraft:gold_ingot").tip(L.t(
                "Sells several items in a row at your saved prices. Added by %s.",
                "Vend plusieurs objets à la suite, à tes prix enregistrés. Ajouté par %s.").formatted(ZenkaiSMPUtilities.NAME)));
    }
}
