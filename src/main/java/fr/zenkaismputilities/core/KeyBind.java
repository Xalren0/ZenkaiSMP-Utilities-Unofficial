package fr.zenkaismputilities.core;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/** Key choice in the news and the first setup. */
public final class KeyBind {
    private KeyBind() {}

    private static KeyMapping waiting;

    public static Ui.Btn button(int x, int y, int w, KeyMapping key, Runnable refresh) {
        return button(x, y, w, "", key, refresh);
    }

    /**
     * @param name name shown in front of the key, or empty
     */
    public static Ui.Btn button(int x, int y, int w, String name, KeyMapping key, Runnable refresh) {
        String label = waiting == key ? L.t("Press a key...")
                : key.isUnbound() ? L.t("Choose a key") : key.getTranslatedKeyMessage().getString();
        return new Ui.Btn(x, y, w, name.isEmpty() ? label : name, name.isEmpty() ? "" : label, () -> {
            waiting = key;
            refresh.run();
        });
    }

    public static void cancel() {
        waiting = null;
    }

    public static void set(KeyMapping mapping, InputConstants.Key key) {
        mapping.setKeyModifierAndCode(KeyModifier.NONE, key);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** True when the press was used. Escape cancels, Delete removes the key. */
    public static boolean key(int keyCode, int scanCode) {
        if (waiting == null) return false;
        if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
            set(waiting, keyCode == GLFW.GLFW_KEY_DELETE ? InputConstants.UNKNOWN : InputConstants.getKey(keyCode, scanCode));
        }
        waiting = null;
        return true;
    }

    /** Left click is used to operate the screen: it cancels instead of being chosen. */
    public static boolean mouse(int button) {
        if (waiting == null) return false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) set(waiting, InputConstants.Type.MOUSE.getOrCreate(button));
        waiting = null;
        return true;
    }
}
