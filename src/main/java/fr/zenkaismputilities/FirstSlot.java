package fr.zenkaismputilities;

import java.lang.reflect.Method;

/**
 * Option « Réserver le premier emplacement de la barre » de ZenkaiExtra : le serveur n'y range rien, cette case reste donc
 * vide même quand l'inventaire est plein.
 */
final class FirstSlot {
    private FirstSlot() {}

    private static boolean searched;
    private static Method option;

    static boolean reserved() {
        try {
            if (!searched) {
                searched = true;
                option = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.ZenkaiFeatureOptions").getMethod("reserveFirstSlot");
            }
            return option != null && (boolean) option.invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            // Sans l'option, toutes les cases comptent, comme avant.
            option = null;
            return false;
        }
    }
}
