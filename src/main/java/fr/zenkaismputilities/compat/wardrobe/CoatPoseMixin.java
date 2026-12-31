package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Coat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Body points and volumes read by the cape (Coat). */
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
