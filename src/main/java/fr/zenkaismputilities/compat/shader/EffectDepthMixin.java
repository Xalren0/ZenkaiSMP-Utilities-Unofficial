package fr.zenkaismputilities.compat.shader;

import fr.zenkaismputilities.render.ShaderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DragonMineZ attacks and effects stopped by blocks: it does not restore the depth test, turned off by the previous draw. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.PlayerEffectsRenderHandler", remap = false)
public abstract class EffectDepthMixin {
    @Inject(method = "renderEffects", require = 0, remap = false, at = {
            @At(value = "INVOKE", target =
            "Lcom/dragonminez/client/render/util/PlayerEffectQueue$KiRenderTask;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;)V",
            remap = false),
            @At(value = "INVOKE", target = "Lcom/dragonminez/client/render/util/PlayerEffectQueue$DeferredEffectTask;render()V", remap = false)})
    private static void zenkaismp$depth(CallbackInfo ci) {
        ShaderView.solidBlocks();
    }
}
