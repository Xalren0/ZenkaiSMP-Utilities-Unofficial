package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.DhLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ne prépare pas en boucle des morceaux de terrain que Distant Horizons jette aussitôt. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.QuadTree.QuadTreeTickNodeHolder", remap = false)
public abstract class DhLoadMixin {
    @Inject(method = "addLoadSection", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$skip(@Coerce Object section, CallbackInfo ci) {
        if (DhLimit.never(section)) ci.cancel();
    }
}
