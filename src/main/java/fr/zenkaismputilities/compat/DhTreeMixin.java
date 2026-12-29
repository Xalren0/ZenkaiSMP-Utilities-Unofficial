package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.DhLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Un morceau de terrain n'attend plus son parent quand ce parent ne pourra jamais être dessiné. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.QuadTree.LodQuadTree", remap = false)
public abstract class DhTreeMixin {
    @Redirect(method = "recursivelyUpdateRenderSectionNode", require = 0, remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/seibel/distanthorizons/core/render/QuadTree/LodRenderSection;canRender()Z"))
    private boolean zenkaismp$parentReady(@Coerce Object parent) {
        return ((DhLimit.Section) parent).zenkaismp$ready() || DhLimit.never(parent);
    }
}
