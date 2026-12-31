package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Coat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Shape of the coat, once its tail is computed (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.Sobretudo$Medida", remap = false)
public abstract class CoatShapeMixin {
    @Shadow @Final float quadrilY;
    @Shadow @Final float quadrilZ;
    @Shadow @Final private float[][] caixa;

    @Inject(method = "curva", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$shape(@Coerce Object cloth, CallbackInfoReturnable<?> cir) {
        if (cloth instanceof Coat.Cloth points) Coat.shaped(points.zenkaismp$points(), quadrilY, quadrilZ, caixa);
    }
}
