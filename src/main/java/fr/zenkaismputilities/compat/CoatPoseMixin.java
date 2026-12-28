package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Coat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Points et volumes du corps que lit la cape (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaPose", remap = false)
public abstract class CoatPoseMixin implements Coat.Pose {
    @Shadow @Final float[] tronco;
    @Shadow @Final float[] caixas;

    @Override
    public float[] zenkaismp$boxes() {
        return caixas;
    }

    @Override
    public float[] zenkaismp$trunk() {
        return tronco;
    }
}
