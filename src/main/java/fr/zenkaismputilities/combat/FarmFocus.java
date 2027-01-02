package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.mixin.AttackAccess;
import fr.zenkaismputilities.mixin.MouseAccess;
import fr.zenkaismputilities.session.SleepMode;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.phys.HitResult;

/**
 * The farm autoclick of ZenkaiExtra (B key) stops as soon as a screen opens (menus() carries on in its place), and the game opens its
 * menu when its window is not in front. While it runs, that menu no longer opens. The player's F3+P option is not changed.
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
     * A screen just closed while the window was behind (wheel opened by Alt+Tab). The game then does not grab the mouse again, and
     * without it stops hitting: put things back as if the screen had never opened.
     */
    public static void left(Minecraft mc) {
        ((MouseAccess) mc.mouseHandler).zenkaismp$grabbed(true);
        away = true;
    }

    /** On returning to the game, the mouse is really grabbed. Called before the game reads the keys. */
    public static void back(Minecraft mc) {
        if (!away || (mc.screen == null && !mc.isWindowActive())) return;
        away = false;
        if (mc.screen != null) return;
        ((MouseAccess) mc.mouseHandler).zenkaismp$grabbed(false);
        mc.mouseHandler.grabMouse();
        // Grabbing the mouse blocks the attack for as long as the key is held, and the autoclick always holds it.
        mc.options.keyAttack.setDown(false);
    }

    /** Only asked when the window is not in front. */
    public static boolean active() {
        return SleepMode.asleep() || Settings.get().general.farmFocus && clicking();
    }

    /**
     * No menu stops the autoclick any more: the hit is requested from the game, without touching keys or mouse. DragonMineZ refuses any
     * hit as soon as a screen is open: it is set aside for the duration of this call. Like ZenkaiExtra, nothing happens when aiming at a
     * block.
     */
    public static void menus(Minecraft mc) {
        Screen open = mc.screen;
        if (open == null || open instanceof ReceivingLevelScreen || mc.player == null || mc.player.isDeadOrDying()
                || mc.getOverlay() != null || !clicking()) return;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return;
        mc.screen = null;
        try {
            ((AttackAccess) mc).zenkaismp$attack(true);
        } finally {
            if (mc.screen == null) mc.screen = open;
        }
    }

    public static boolean clicking() {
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
