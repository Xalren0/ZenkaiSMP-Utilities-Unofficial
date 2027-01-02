package fr.zenkaismputilities.quality;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import java.util.Optional;
import net.minecraftforge.fml.ModList;

/** The shader of Oculus, on or off, by reflection. Which one it is stays the choice of the player. */
final class Shaders {
    private Shaders() {}

    private static final String IRIS = "net.irisshaders.iris.Iris";
    private static boolean broken;

    private static Object config() throws ReflectiveOperationException {
        return Reflect.method(Class.forName(IRIS), "getIrisConfig").invoke(null);
    }

    private static void broke(Throwable why) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("Oculus cannot be set", why);
    }

    /** Name of the pack chosen by the player, null without one or without Oculus. */
    static String pack() {
        if (broken || !ModList.get().isLoaded("oculus")) return null;
        try {
            return (String) ((Optional<?>) Reflect.call(config(), "getShaderPackName")).orElse(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broke(e);
            return null;
        }
    }

    static boolean on() {
        if (pack() == null) return false;
        try {
            return (boolean) Reflect.call(config(), "areShadersEnabled");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broke(e);
            return false;
        }
    }

    /** True when Oculus reloaded: it then draws the terrain again by itself. The image freezes for a few seconds. */
    static boolean set(boolean on) {
        if (pack() == null || on() == on) return false;
        try {
            Object config = config();
            Reflect.method(config.getClass(), "setShadersEnabled", boolean.class).invoke(config, on);
            Reflect.call(config, "save");
            Reflect.method(Class.forName(IRIS), "reload").invoke(null);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broke(e);
            return false;
        }
    }
}
