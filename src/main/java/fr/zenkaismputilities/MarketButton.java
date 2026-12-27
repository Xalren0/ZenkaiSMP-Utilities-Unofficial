package fr.zenkaismputilities;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Bouton « Vente auto » dans l'hôtel des ventes du serveur (/ah), pour trouver notre menu sans le chercher. */
public final class MarketButton {
    private MarketButton() {}

    /** Écran du modpack, visé par son nom : s'il change, le bouton disparaît et rien d'autre ne casse. */
    private static final String MARKET = "com.nonopichy.yggdrasilremake.client.market.MarketScreen";
    /** Largeur de la plaque du titre, au milieu du bandeau. */
    private static final int PLATE = 130;

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!Settings.get().marketButton || !screen.getClass().getName().equals(MARKET)) return;
        // Mêmes calculs que l'écran du serveur : le bandeau orange, à gauche du titre, n'a aucun bouton.
        int w = Math.min(460, Math.max(240, screen.width - 40)), h = Math.min(295, Math.max(160, screen.height - 64));
        int x = (screen.width - w) / 2, y = (screen.height - h) / 2 + 6;
        String label = L.t("Auto sell", "Vente auto");
        int bw = Math.min(Ui.width(label) + 30, (w - PLATE) / 2 - 6);
        event.addListener(new Market.Button(x + 2, y - 16, bw, 16, () -> label,
                () -> screen.getMinecraft().setScreen(new SellScreen(true))).icon("minecraft:gold_ingot").tip(L.t(
                "Sells several items in a row at your saved prices. Added by %s.",
                "Vend plusieurs objets à la suite, à tes prix enregistrés. Ajouté par %s.").formatted(ZenkaiSMPUtilities.NAME)));
    }
}
