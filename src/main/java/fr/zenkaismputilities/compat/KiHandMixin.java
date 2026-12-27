package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.KiView;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Arme de ki tenue par le bras de la première personne simple. DragonMineZ n'appelle cette fonction que pour elle,
 * entre un pushPose et un popPose : il n'y a rien à remettre en place.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.DMZRenderHand", remap = false)
public abstract class KiHandMixin {
    @Inject(method = "renderKiPartTex", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$kiWeapon(PoseStack pose, MultiBufferSource buffer, int light, ModelPart part, float[] color,
                                    ResourceLocation texture, CallbackInfo ci) {
        float view = KiView.scale();
        if (view <= 0) ci.cancel();
        // La main des trois modèles est en (-6, 14, 0), sur un modèle compté depuis 24 vers le bas.
        else if (view < 1) KiView.shrink(pose, -6 / 16f, 10 / 16f, 0);
    }
}
