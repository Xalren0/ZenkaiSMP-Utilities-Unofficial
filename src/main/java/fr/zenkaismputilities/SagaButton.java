package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Gros bouton ON / OFF dans le menu des quêtes du serveur : enchaîne la saga affichée. Cet écran ne dessine que ses propres
 * boutons, donc le nôtre est dessiné par-dessus et lit le clic avant lui.
 */
public final class SagaButton {
    private SagaButton() {}

    private static final String SCREEN = "com.nonopichy.yggdrasilremake.client.zenkai.questui.ZenkaiQuestScreen", TREE = "com.dragonminez.client.gui.character.QuestTreeScreen";
    private static final int GREEN = 0xFF2E8B3D, GREEN_HOVER = 0xFF39A64B, GREEN_LINE = 0xFF7BE08C;

    private static boolean searched;
    private static Field sagas, index, invite, confirm;
    private static Method id;
    /** Place du bouton, à l'écran. */
    private static int x, y, w, h;

    private static boolean on(Screen screen) {
        if (!Settings.get().sagaButton || screen == null || !screen.getClass().getName().equals(SCREEN)) return false;
        if (!searched) {
            searched = true;
            try {
                Class<?> tree = Class.forName(TREE);
                index = Reflect.field(tree, "currentSagaIndex");
                invite = Reflect.field(tree, "invitePopupOpen");
                confirm = Reflect.field(tree, "confirmOverlayOpen");
                id = Class.forName("com.dragonminez.common.quest.Saga").getMethod("getId");
                sagas = Reflect.field(tree, "availableSagas");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                fail(e);
            }
        }
        return sagas != null;
    }

    private static void fail(Throwable why) {
        sagas = null;
        ZenkaiSMPUtilities.LOGGER.warn("Quest menu changed, no saga button in it", why);
    }

    /** Saga affichée, null si une fenêtre du menu est ouverte par-dessus. */
    private static String shown(Screen screen) throws ReflectiveOperationException {
        if (invite.getBoolean(screen) || confirm.getBoolean(screen)) return null;
        List<?> all = (List<?>) sagas.get(screen);
        int at = index.getInt(screen);
        return at < 0 || at >= all.size() ? null : (String) id.invoke(all.get(at));
    }

    /** Mêmes calculs que l'écran du serveur : l'espace libre du bandeau, à gauche de la plaque QUEST TREE. */
    private static void place(Screen screen) {
        float scale = Math.max(0.1f, Math.min(screen.width / 760f, screen.height / 400f));
        int left = 24, right = Math.round(screen.width / scale) / 2 - 76;
        x = Math.round(left * scale);
        y = Math.round(17 * scale);
        w = Math.round(Math.min(190, right - left) * scale);
        h = Math.round(27 * scale);
    }

    private static boolean over(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!on(screen)) return;
        try {
            String saga = shown(screen);
            if (saga == null) return;
            place(screen);
            GuiGraphics g = event.getGuiGraphics();
            int mx = event.getMouseX(), my = event.getMouseY();
            boolean lit = SagaChain.on(saga), hover = over(mx, my);
            Market.box(g, x, y, w, h, lit ? hover ? GREEN_HOVER : GREEN : hover ? Market.HOVER : Market.CARD, lit ? GREEN_LINE : hover ? Market.GOLD : Market.LINE);
            // Interrupteur dessiné : l'état se voit sans lire.
            int sh = Math.max(6, h - 8), sw = sh * 2 - 2, sx = x + 5, sy = y + (h - sh) / 2;
            Market.box(g, sx, sy, sw, sh, lit ? 0xFF1C5A27 : 0xFF2A2520, lit ? GREEN_LINE : Market.DIM);
            g.fill(lit ? sx + sw - sh + 2 : sx + 2, sy + 2, lit ? sx + sw - 2 : sx + sh - 2, sy + sh - 2, lit ? 0xFFFFFFFF : Market.DIM);
            String text = lit ? L.t("Auto saga: ON", "Saga auto : ON") : L.t("Auto saga: OFF", "Saga auto : OFF");
            Market.center(g, text, (sx + sw + x + w) / 2, y + (h - 8) / 2, x + w - sx - sw - 6, lit || hover ? Market.TEXT : Market.SOFT);
            if (hover) {
                g.renderTooltip(Ui.font(), Ui.font().split(Ui.text(lit ? L.t(
                        "This saga plays by itself: each quest starts the moment its conditions are met, once this menu is closed. Click to stop.",
                        "Cette saga s'enchaîne toute seule : chaque quête démarre dès que ses conditions sont remplies, une fois ce menu fermé. Clique pour arrêter.") : L.t(
                        "Click, close the menu and play: rewards are claimed and each quest of this saga starts the moment you reach the right place.",
                        "Clique, ferme le menu et joue : les récompenses sont réclamées et chaque quête de cette saga démarre dès que tu arrives au bon endroit.")), 220), mx, my);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (event.getButton() != 0 || !on(screen)) return;
        try {
            String saga = shown(screen);
            if (saga == null) return;
            place(screen);
            if (!over(event.getMouseX(), event.getMouseY())) return;
            Sfx.click();
            SagaChain.press(saga);
            event.setCanceled(true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }
}
