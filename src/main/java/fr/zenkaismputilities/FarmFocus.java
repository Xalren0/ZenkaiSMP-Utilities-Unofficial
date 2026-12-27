package fr.zenkaismputilities;

import java.lang.reflect.Method;

/**
 * L'autoclick des farms de ZenkaiExtra (touche B) s'arrête dès qu'un écran s'ouvre, et le jeu ouvre son menu quand sa
 * fenêtre n'est plus au premier plan. Tant qu'il tourne, ce menu ne s'ouvre plus. L'option F3+P du joueur n'est pas modifiée.
 */
public final class FarmFocus {
    private FarmFocus() {}

    private static boolean searched;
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

    /** Demandé seulement quand la fenêtre n'est pas au premier plan. */
    public static boolean active() {
        if (!Settings.get().farmFocus) return false;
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
