package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/** Choix d'une touche dans les nouveautés et la première configuration. */
final class KeyBind {
    private KeyBind() {}

    private static KeyMapping waiting;

    static Ui.Btn button(int x, int y, int w, KeyMapping key, Runnable refresh) {
        return button(x, y, w, "", key, refresh);
    }

    /** @param name nom affiché devant la touche, ou vide */
    static Ui.Btn button(int x, int y, int w, String name, KeyMapping key, Runnable refresh) {
        String label = waiting == key ? L.t("Press a key...", "Appuie...")
                : key.isUnbound() ? L.t("Choose a key", "Choisir") : key.getTranslatedKeyMessage().getString();
        return new Ui.Btn(x, y, w, name.isEmpty() ? label : name, name.isEmpty() ? "" : label, () -> {
            waiting = key;
            refresh.run();
        });
    }

    static void cancel() {
        waiting = null;
    }

    static void set(KeyMapping mapping, InputConstants.Key key) {
        mapping.setKeyModifierAndCode(KeyModifier.NONE, key);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** Vrai si l'appui a servi. Échap annule, Suppr enlève la touche. */
    static boolean key(int keyCode, int scanCode) {
        if (waiting == null) return false;
        if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
            set(waiting, keyCode == GLFW.GLFW_KEY_DELETE ? InputConstants.UNKNOWN : InputConstants.getKey(keyCode, scanCode));
        }
        waiting = null;
        return true;
    }

    /** Le clic gauche sert à utiliser l'écran : il annule au lieu d'être choisi. */
    static boolean mouse(int button) {
        if (waiting == null) return false;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) set(waiting, InputConstants.Type.MOUSE.getOrCreate(button));
        waiting = null;
        return true;
    }
}
