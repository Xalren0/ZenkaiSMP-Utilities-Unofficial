package fr.zenkaismputilities.compat.aura;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.KiView;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ki weapon held by the arm of simple first person. DragonMineZ only calls this method for it, between a pushPose and a popPose: there is
 * nothing to restore.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.DMZRenderHand", remap = false)
public abstract class KiHandMixin {
    @Inject(method = "renderKiPartTex", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$kiWeapon(PoseStack pose, MultiBufferSource buffer, int light, ModelPart part, float[] color,
                                    ResourceLocation texture, CallbackInfo ci) {
        float view = KiView.scale();
        if (view <= 0) ci.cancel();
        // The hand of the three models is at (-6, 14, 0), on a model measured from 24 downwards.
        else if (view < 1) KiView.shrink(pose, -6 / 16f, 10 / 16f, 0);
    }
}
