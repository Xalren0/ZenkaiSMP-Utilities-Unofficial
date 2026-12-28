package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Touches à presser des actions de ZenkaiExtra (timerifts, Janemba, fusion, entraînements). Il attend une place du clavier
 * (codes GLFW) mais écrit la lettre du QWERTY : on ne change que la lettre écrite, jamais la touche attendue ni l'envoi.
 */
public final class KeyLabels {
    private KeyLabels() {}

    private static final String[] NAMES = new String[26];
    private static long read = -1;

    public static boolean on() {
        Settings s = Settings.get();
        return KeyLogic.on(s.azertyKeys, s.language, Minecraft.getInstance().options.languageCode);
    }

    static void set(boolean on) {
        Settings.get().azertyKeys = on ? 1 : 0;
    }

    public static String letter(String asked) {
        return on() ? KeyLogic.letter(asked, KeyLabels::real) : asked;
    }

    public static String sentence(String text) {
        return on() ? KeyLogic.sentence(text, KeyLabels::real) : text;
    }

    /** Fusion : elle suit les touches de marche du joueur, dont le jeu garde le nom du premier affichage. */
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

    /** Relu chaque seconde : le joueur peut changer de clavier dans Windows sans fermer le jeu. */
    private static String real(int key) {
        long now = Util.getMillis();
        if (read < 0 || now - read > 1000) {
            read = now;
            for (int i = 0; i < NAMES.length; i++) NAMES[i] = GLFW.glfwGetKeyName('A' + i, -1);
        }
        return NAMES[key - 'A'];
    }
}
