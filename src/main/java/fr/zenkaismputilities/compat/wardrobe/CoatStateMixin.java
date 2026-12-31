package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Coat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** The coat under this cape, and the last touch-up of its points (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaEstado", remap = false)
public abstract class CoatStateMixin implements Coat.Holder {
    @Unique private Coat zenkaismp$coat;

    @Override
    public void zenkaismp$coat(Coat coat) {
        zenkaismp$coat = coat;
    }

    @Inject(method = "quadro", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$take(@Coerce Object pose, int detail, double x, double y, double z, float ground, float wx, float wy, float wz,
            boolean paused, boolean free, long nanos, CallbackInfoReturnable<float[]> cir) {
        Coat.direct(this);
    }

    @Inject(method = "quadro", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$push(@Coerce Object pose, int detail, double x, double y, double z, float ground, float wx, float wy, float wz,
            boolean paused, boolean free, long nanos, CallbackInfoReturnable<float[]> cir) {
        if (zenkaismp$coat != null && pose instanceof Coat.Pose body) zenkaismp$coat.push(cir.getReturnValue(), body);
    }
}
