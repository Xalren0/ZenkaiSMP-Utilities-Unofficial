package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;

/**
 * Hair for male Majins. DragonMineZ only gives it to the female ones, but its server keeps and shares the hair of every race: the
 * choice is made in its own menus (Mr. Popo, character customization) and goes through its own messages, nothing of ours is sent.
 */
public final class MajinHair {
    private MajinHair() {}

    private static boolean broken;

    /** Called for every head drawn: no allocation. */
    public static boolean allowed(Object sheet) {
        if (sheet == null || broken || !Settings.get().wardrobe.majinHair) return false;
        try {
            return "majin".equalsIgnoreCase((String) Reflect.call(sheet, "getRace"));
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            return false;
        }
    }
}
