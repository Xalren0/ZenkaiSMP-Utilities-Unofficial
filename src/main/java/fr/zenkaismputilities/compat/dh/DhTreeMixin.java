package fr.zenkaismputilities.compat.dh;

import fr.zenkaismputilities.render.DhLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A terrain section no longer waits for its parent when that parent can never be drawn. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.QuadTree.LodQuadTree", remap = false)
public abstract class DhTreeMixin {
    @Redirect(method = "recursivelyUpdateRenderSectionNode", require = 0, remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/seibel/distanthorizons/core/render/QuadTree/LodRenderSection;canRender()Z"))
    private boolean zenkaismp$parentReady(@Coerce Object parent) {
        return ((DhLimit.Section) parent).zenkaismp$ready() || DhLimit.never(parent);
    }

    /**
     * The zoom may start or end during this computation, done apart from the drawing. Distant Horizons then stopped on an error and lost
     * its whole update; it now does as during a zoom, and corrects itself at the next computation.
     */
    @ModifyConstant(method = "recursivelyUpdateRenderSectionNode", constant = @Constant(doubleValue = 1.0), require = 0, remap = false)
    private double zenkaismp$zoomChanged(double notZoomed) {
        return 0;
    }
}
