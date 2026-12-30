package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.DhLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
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

    /**
     * Le zoom peut commencer ou finir pendant ce calcul, fait à part du dessin. Distant Horizons s'arrêtait alors sur une erreur et
     * perdait toute sa mise à jour ; il fait maintenant comme pendant un zoom, et corrige au calcul suivant.
     */
    @ModifyConstant(method = "recursivelyUpdateRenderSectionNode", constant = @Constant(doubleValue = 1.0), require = 0, remap = false)
    private double zenkaismp$zoomChanged(double notZoomed) {
        return 0;
    }
}
