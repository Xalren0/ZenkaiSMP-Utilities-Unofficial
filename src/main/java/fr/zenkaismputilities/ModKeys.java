package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/** The keys of the mod: their definition, their copy in our settings and their reading. */
public final class ModKeys {
    private ModKeys() {}

    private static final String CATEGORY = "key.categories.zenkaismp_utilities";

    public static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_KP_9);
    public static final KeyMapping WHEEL = key("wheel", GLFW.GLFW_KEY_LEFT_ALT);
    public static final KeyMapping MODE = key("mode", InputConstants.UNKNOWN.getValue());
    /** To hold in order to change the camera distance with the wheel. */
    public static final KeyMapping ZOOM = key("zoom", GLFW.GLFW_KEY_LEFT_CONTROL);
    /** OptiFine-like zoom: unbound by default. */
    public static final KeyMapping LOOK = key("look", InputConstants.UNKNOWN.getValue());
    /** Technique wheel: first side button of the mouse, as requested by the author. */
    public static final KeyMapping SPELLS = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".spells", KeyConflictContext.IN_GAME,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_4, CATEGORY);
    public static final KeyMapping FREE = key("freeview", GLFW.GLFW_KEY_RIGHT_ALT);
    public static final KeyMapping PHOTO = key("photo", GLFW.GLFW_KEY_F6);
    public static final KeyMapping WHEEL_ADD = key("wheeladd", GLFW.GLFW_KEY_KP_ADD);
    public static final KeyMapping WHEEL_REMOVE = key("wheelremove", GLFW.GLFW_KEY_KP_SUBTRACT);
    /** Next skin preset: unbound by default. */
    public static final KeyMapping NEXT_PRESET = key("preset", InputConstants.UNKNOWN.getValue());
    public static final KeyMapping NEXT_SPELLS = key("spellpreset", InputConstants.UNKNOWN.getValue());
    /** Form presets: unbound by default. */
    public static final KeyMapping FORMS = key("forms", InputConstants.UNKNOWN.getValue());
    public static final KeyMapping NEXT_FORM = key("nextform", InputConstants.UNKNOWN.getValue());
    /** Favourite item: unbound by default. */
    public static final KeyMapping FAVORITE = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".favorite", KeyConflictContext.UNIVERSAL,
            InputConstants.UNKNOWN, CATEGORY);
    /** Pauses stable flight for a while: unbound by default. */
    public static final KeyMapping STABLE = key("stable", InputConstants.UNKNOWN.getValue());
    /** Dashboard: unbound by default. */
    public static final KeyMapping DASH = key("dash", InputConstants.UNKNOWN.getValue());
    /** Closes the game instantly: unbound by default, to avoid an accidental press. */
    public static final KeyMapping CRASH = new KeyMapping("key." + ZenkaiSMPUtilities.ID + ".crash", KeyConflictContext.UNIVERSAL,
            InputConstants.UNKNOWN, CATEGORY);
    private static final KeyMapping[] KEYS = {MENU, WHEEL, MODE, ZOOM, FREE, PHOTO, WHEEL_ADD, WHEEL_REMOVE, LOOK, SPELLS, NEXT_PRESET,
            NEXT_SPELLS,
            FORMS, NEXT_FORM, FAVORITE, CRASH, STABLE, DASH};

    private static boolean restored;

    static void first() {
        if (restored) return;
        restored = true;
        restore();
        remember();
    }

    /** Keys are also kept in our settings, in case options.txt gets replaced. */
    private static void restore() {
        boolean changed = false;
        for (KeyMapping key : KEYS) {
            String saved = Settings.get().general.keys.get(key.getName());
            if (saved == null) continue;
            try {
                String[] part = saved.split("\\|");
                key.setKeyModifierAndCode(KeyModifier.valueOf(part[0]), InputConstants.getKey(part[1]));
                changed = true;
            } catch (Exception e) {
                ZenkaiSMPUtilities.LOGGER.warn("Bad saved key {}", saved, e);
            }
        }
        if (giveSpells()) changed = true;
        if (changed) {
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
        }
    }

    /** Only once: the technique wheel used to be unbound. A key already chosen, or a button already taken, does not change. */
    private static boolean giveSpells() {
        Settings s = Settings.get();
        if (s.spell.spellKeyGiven) return false;
        s.spell.spellKeyGiven = true;
        if (!SPELLS.isUnbound()) return false;
        for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
            if (other != SPELLS && other.getKey().equals(SPELLS.getDefaultKey())) return false;
        }
        SPELLS.setKeyModifierAndCode(KeyModifier.NONE, SPELLS.getDefaultKey());
        return true;
    }

    /** Optional keys: Delete removes them. */
    public static boolean optional(KeyMapping key) {
        return key == LOOK || key == SPELLS || key == MODE || key == NEXT_PRESET || key == NEXT_SPELLS || key == FORMS || key == NEXT_FORM
                || key == FAVORITE || key == CRASH || key == STABLE || key == DASH;
    }

    static void remember() {
        Settings s = Settings.get();
        for (KeyMapping key : KEYS) {
            s.general.keys.put(key.getName(), key.getKeyModifier().name() + "|" + key.saveString());
        }
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key." + ZenkaiSMPUtilities.ID + "." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static void register(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : KEYS) event.register(key);
    }

    /** Resets every key of the mod to its default. */
    public static void resetAll() {
        reset(KEYS);
    }

    /** Resets the given keys to their defaults. */
    public static void reset(KeyMapping... keys) {
        for (KeyMapping key : keys) {
            key.setKeyModifierAndCode(key.getDefaultKeyModifier(), key.getDefaultKey());
        }
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** Direct read of the key: works even when it is also used for something else. */
    public static boolean held(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        // CTRL by default for the zoom: both CTRL keys count.
        if (mapping == ZOOM && key.getValue() == GLFW.GLFW_KEY_LEFT_CONTROL) return Screen.hasControlDown();
        return key.getValue() >= 0 && InputConstants.isKeyDown(window, key.getValue());
    }
}
