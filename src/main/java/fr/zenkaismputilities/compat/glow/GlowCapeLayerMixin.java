package fr.zenkaismputilities.compat.glow;

import fr.zenkaismputilities.render.GlowMask;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers the buffer of the current player, which GeoArmorRenderer forgets: see GlowCapeMixin. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.layer.ItemArmorGeoLayer", remap = false)
public abstract class GlowCapeLayerMixin {
    private static final String BONE =
            "renderForBone(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/LivingEntity;Lsoftware/bernie/geckolib/cache/object/GeoBone;"
            + "Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V";

    @ModifyVariable(method = BONE, at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private MultiBufferSource zenkaismp$keep(MultiBufferSource source) {
        GlowMask.wearing(source);
        return source;
    }

    @Inject(method = BONE, at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$forget(CallbackInfo ci) {
        GlowMask.wearing(null);
    }
}
