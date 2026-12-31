package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.AngelMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Colour of the Angel silhouette, for the fast rendering (AngelMask). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel", remap = false)
public abstract class AngelPaintMixin implements AngelMask.Paint {
    @Shadow private int corBase;
    @Shadow private int corVar;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$keep(CallbackInfo ci) {
        AngelMask.created(this);
    }

    @Override
    public int zenkaismp$paint() {
        return corBase & 255 | (corVar & 255) << 8 | 255 << 24;
    }
}
