package fr.zenkaismputilities.item;

import java.lang.reflect.Method;

/**
 * ZenkaiExtra option "Reserve the first hotbar slot": the server puts nothing there, so this slot stays empty even when the inventory is
 * full.
 */
public final class FirstSlot {
    private FirstSlot() {}

    private static boolean searched;
    private static Method option;

    public static boolean reserved() {
        try {
            if (!searched) {
                searched = true;
                option = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.ZenkaiFeatureOptions").getMethod("reserveFirstSlot");
            }
            return option != null && (boolean) option.invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            // Without the option, all slots count, as before.
            option = null;
            return false;
        }
    }
}
