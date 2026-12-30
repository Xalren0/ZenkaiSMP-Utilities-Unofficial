package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;

/** Le Ki d'un préset de forme : la touche de charge de DragonMineZ est tenue à la place du joueur. */
final class FormKi {
    private FormKi() {}

    /** Une forme à charger fait déjà monter le Ki : elle passe avant lui. */
    static final boolean FIRST = false;

    /** À chaque tick, tant que le Ki est sous target. since : début de cette étape. */
    static void raise(Minecraft mc, FormLogic.State now, int target, long since, long time) throws ReflectiveOperationException {
        Forms.hold(mc, "KI_CHARGE");
    }
}
