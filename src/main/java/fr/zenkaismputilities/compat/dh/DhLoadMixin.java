package fr.zenkaismputilities.compat.dh;

import fr.zenkaismputilities.render.DhLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Does not keep preparing terrain sections that Distant Horizons throws away at once. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.QuadTree.QuadTreeTickNodeHolder", remap = false)
public abstract class DhLoadMixin {
    @Inject(method = "addLoadSection", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$skip(@Coerce Object section, CallbackInfo ci) {
        if (DhLimit.never(section)) ci.cancel();
    }
}
