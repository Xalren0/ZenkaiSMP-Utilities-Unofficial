package fr.zenkaismputilities.core;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Keys to press for ZenkaiExtra actions (time rifts, Janemba, fusion, trainings). It expects a place on the keyboard (GLFW codes) but
 * writes the QWERTY letter: only the written letter changes, never the expected key nor what is sent.
 */
public final class KeyLabels {
    private KeyLabels() {}

    private static final String[] NAMES = new String[26];
    private static long read = -1;

    public static boolean on() {
        Settings s = Settings.get();
        return KeyLogic.on(s.general.azertyKeys, s.general.language, Minecraft.getInstance().options.languageCode);
    }

    public static void set(boolean on) {
        Settings.get().general.azertyKeys = on ? 1 : 0;
    }

    public static String letter(String asked) {
        return on() ? KeyLogic.letter(asked, KeyLabels::real) : asked;
    }

    public static String sentence(String text) {
        return on() ? KeyLogic.sentence(text, KeyLabels::real) : text;
    }

    /** Fusion: it follows the player's walking keys, whose name the game keeps from the first display. */
    public static String move(int index, String shown) {
        if (!on()) return shown;
        var options = Minecraft.getInstance().options;
        KeyMapping key = switch (index) {
            case 0 -> options.keyUp;
            case 1 -> options.keyLeft;
            case 2 -> options.keyDown;
            default -> options.keyRight;
        };
        int code = key.getKey().getValue();
        if (key.getKey().getType() != InputConstants.Type.KEYSYM || code < 'A' || code > 'Z') return shown;
        return KeyLogic.letter(String.valueOf((char) code), KeyLabels::real);
    }

    /** Read again every second: the player may change keyboards in Windows without closing the game. */
    private static String real(int key) {
        long now = Util.getMillis();
        if (read < 0 || now - read > 1000) {
            read = now;
            for (int i = 0; i < NAMES.length; i++) NAMES[i] = GLFW.glfwGetKeyName('A' + i, -1);
        }
        return NAMES[key - 'A'];
    }
}
