package fr.zenkaismputilities.core;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatSave;
import fr.zenkaismputilities.menu.ConfigScreen;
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

/** Key that stops the game instantly, without disconnection or menu: only the Java process of this game. Unbound by default. */
public final class CrashKey {
    private CrashKey() {}

    private static void quit() {
        // A setting changed right before is kept.
        try {
            Settings.get().save();
            ChatSave.save();
        } catch (RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Settings not saved", e);
        }
        Disk.flush();
        // Without the normal shutdown, which waits for saves, threads and other mods.
        Runtime.getRuntime().halt(0);
    }

    private static boolean armed() {
        KeyMapping key = ModKeys.CRASH;
        if (key.isUnbound() || !key.getKeyModifier().isActive(null)) return false;
        Screen screen = Minecraft.getInstance().screen;
        // A screen where keys are chosen: pressing it must not close the game.
        return !(screen instanceof KeyBindsScreen) && !(screen instanceof ConfigScreen);
    }

    /** A key that types a character closes nothing during text input. */
    private static boolean writes(int key) {
        Screen screen = Minecraft.getInstance().screen;
        return screen != null && screen.getFocused() instanceof EditBox
                && (key < GLFW.GLFW_KEY_ESCAPE || key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_EQUAL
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
        if (ModKeys.CRASH.matches(key, scan) && armed() && !writes(key)) quit();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() == GLFW.GLFW_PRESS && ModKeys.CRASH.matchesMouse(event.getButton()) && armed()) quit();
    }
}
