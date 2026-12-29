package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.GlowMask;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Le reflet d'enchantement est dessiné, mais n'entre plus dans le masque du contour lumineux (GlowMask). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.shader.TransformationMaskBufferSource", remap = false)
public abstract class GlowShineMixin {
    @Shadow private MultiBufferSource delegate;
    @Shadow private boolean includeOriginal;

    @Inject(method = "m_6299_", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$shine(RenderType type, CallbackInfoReturnable<VertexConsumer> cir) {
        if (delegate != null && includeOriginal && GlowMask.shine(type)) cir.setReturnValue(delegate.getBuffer(type));
    }
}
