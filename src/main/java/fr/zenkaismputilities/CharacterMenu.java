package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Menu du personnage (touche V) : le choix entre la carte Zenkai du serveur et le personnage libre d'avant, qui suit la souris.
 * Le bouton est dans ce menu même, sous le personnage.
 */
public final class CharacterMenu {
    private CharacterMenu() {}

    private static final String SCREEN = "com.dragonminez.client.gui.character.CharacterStatsScreen";
    private static int x, y, w, h;

    /** Vrai pour laisser DragonMineZ dessiner. La carte rend alors sa mémoire. */
    public static boolean free(Object card) {
        if (!Settings.get().freeCharacter) return false;
        if (card instanceof AutoCloseable open) try {
            open.close();
        } catch (Exception e) {
            // Rien n'était ouvert.
        }
        return true;
    }

    private static boolean on(Screen screen) {
        return screen != null && screen.getClass().getName().equals(SCREEN);
    }

    private static String label() {
        return Settings.get().freeCharacter ? L.t("Zenkai card: OFF", "Carte Zenkai : OFF") : L.t("Zenkai card: ON", "Carte Zenkai : ON");
    }

    private static void place(Screen screen) {
        w = Ui.width(label()) + 12;
        h = 14;
        x = (screen.width - w) / 2;
        y = Math.round(screen.height * 0.8f);
    }

    private static boolean over(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!on(event.getScreen())) return;
        place(event.getScreen());
        GuiGraphics g = event.getGuiGraphics();
        boolean hover = over(event.getMouseX(), event.getMouseY());
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        Market.box(g, x, y, w, h, hover ? Market.HOVER : Market.CARD, hover ? Market.GOLD : Market.LINE);
        Market.center(g, label(), x + w / 2, y + 3, w - 4, hover ? Market.TEXT : Market.SOFT);
        g.pose().popPose();
        if (hover) g.renderTooltip(Ui.font(), Ui.font().split(Ui.text(L.t(
                "On: your character holds the Zenkai card. Off: no card animation, your character follows the mouse as before.",
                "Activé : ton personnage tient la carte Zenkai. Désactivé : plus d'animation de carte, ton personnage suit la souris comme avant.")), 200),
                event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 || !on(event.getScreen())) return;
        place(event.getScreen());
        if (!over(event.getMouseX(), event.getMouseY())) return;
        Sfx.click();
        Settings.get().freeCharacter = !Settings.get().freeCharacter;
        Settings.get().save();
        event.setCanceled(true);
    }
}
