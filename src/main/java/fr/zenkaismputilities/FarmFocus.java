package fr.zenkaismputilities;

import fr.zenkaismputilities.mixin.AttackAccess;
import fr.zenkaismputilities.mixin.MouseAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.phys.HitResult;

import java.lang.reflect.Method;

/**
 * L'autoclick des farms de ZenkaiExtra (touche B) s'arrête dès qu'un écran s'ouvre (menus() continue à sa place), et le jeu ouvre son menu quand sa
 * fenêtre n'est plus au premier plan. Tant qu'il tourne, ce menu ne s'ouvre plus. L'option F3+P du joueur n'est pas modifiée.
 */
public final class FarmFocus {
    private FarmFocus() {}

    private static boolean searched, away;
    private static Method on, allowed;

    private static void search() {
        searched = true;
        try {
            Class<?> farm = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.farm.AutoClickClient");
            Method enabled = farm.getMethod("ligado");
            allowed = farm.getMethod("permitido");
            on = enabled;
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.info("ZenkaiExtra auto click not found, the game pauses as usual", e);
        }
    }

    /**
     * Un écran vient de se fermer pendant que la fenêtre était derrière (roue ouverte par Alt+Tab). Le jeu ne reprend
     * alors pas la souris, et sans elle il ne frappe plus : on le remet comme si l'écran ne s'était pas ouvert.
     */
    static void left(Minecraft mc) {
        ((MouseAccess) mc.mouseHandler).zenkaismp$grabbed(true);
        away = true;
    }

    /** Au retour dans le jeu, la souris est vraiment reprise. Appelé avant que le jeu ne lise les touches. */
    static void back(Minecraft mc) {
        if (!away || (mc.screen == null && !mc.isWindowActive())) return;
        away = false;
        if (mc.screen != null) return;
        ((MouseAccess) mc.mouseHandler).zenkaismp$grabbed(false);
        mc.mouseHandler.grabMouse();
        // Reprendre la souris bloque l'attaque tant que la touche reste tenue, et l'autoclick la tient toujours.
        mc.options.keyAttack.setDown(false);
    }

    /** Demandé seulement quand la fenêtre n'est pas au premier plan. */
    public static boolean active() {
        return Settings.get().farmFocus && clicking();
    }

    /**
     * Aucun menu n'arrête plus l'autoclick : la frappe est demandée au jeu, sans toucher aux touches ni à la souris. DragonMineZ refuse
     * tout coup dès qu'un écran est ouvert : il est mis de côté le temps de cet appel. Comme ZenkaiExtra, rien quand on vise un bloc.
     */
    static void menus(Minecraft mc) {
        Screen open = mc.screen;
        if (open == null || open instanceof ReceivingLevelScreen || mc.player == null || mc.player.isDeadOrDying() || mc.getOverlay() != null || !clicking()) return;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return;
        mc.screen = null;
        try {
            ((AttackAccess) mc).zenkaismp$attack(true);
        } finally {
            if (mc.screen == null) mc.screen = open;
        }
    }

    static boolean clicking() {
        if (!searched) search();
        if (on == null) return false;
        try {
            return (boolean) on.invoke(null) && (boolean) allowed.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            on = null;
            return false;
        }
    }
}
