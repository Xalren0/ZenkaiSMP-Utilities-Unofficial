package fr.zenkaismputilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/** Touche qui arrête le jeu à l'instant, sans déconnexion ni menu : seul le processus Java de ce jeu. Sans touche au départ. */
public final class CrashKey {
    private CrashKey() {}

    private static void quit() {
        // Un réglage changé juste avant est gardé.
        try {
            Settings.get().save();
        } catch (RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Settings not saved", e);
        }
        Disk.flush();
        // Sans passer par la fermeture normale, qui attend les sauvegardes, les fils et les autres mods.
        Runtime.getRuntime().halt(0);
    }

    private static boolean armed() {
        KeyMapping key = ClientEvents.CRASH;
        if (key.isUnbound() || !key.getKeyModifier().isActive(null)) return false;
        Screen screen = Minecraft.getInstance().screen;
        // Un écran où l'on choisit les touches : appuyer dessus ne doit pas fermer le jeu.
        return !(screen instanceof KeyBindsScreen) && !(screen instanceof ConfigScreen);
    }

    /** Une touche qui s'écrit ne ferme rien pendant une saisie. */
    private static boolean writes(int key) {
        Screen screen = Minecraft.getInstance().screen;
        return screen != null && screen.getFocused() instanceof EditBox && (key < GLFW.GLFW_KEY_ESCAPE || key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_EQUAL
                || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS) check(event.getKey(), event.getScanCode());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenKey(ScreenEvent.KeyPressed.Pre event) {
        check(event.getKeyCode(), event.getScanCode());
    }

    private static void check(int key, int scan) {
        if (ClientEvents.CRASH.matches(key, scan) && armed() && !writes(key)) quit();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() == GLFW.GLFW_PRESS && ClientEvents.CRASH.matchesMouse(event.getButton()) && armed()) quit();
    }
}
