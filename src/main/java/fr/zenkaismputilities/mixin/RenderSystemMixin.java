package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.HudAlpha;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Les éléments d'interface remettent souvent la couleur à zéro : la transparence est réappliquée ici. */
@Mixin(RenderSystem.class)
public abstract class RenderSystemMixin {
    @ModifyVariable(method = "setShaderColor(FFFF)V", at = @At("HEAD"), argsOnly = true, ordinal = 3, require = 0)
    private static float zenkaismp$alpha(float alpha) {
        return alpha * HudAlpha.current;
    }

    @Inject(method = "disableBlend()V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void zenkaismp$keepBlend(CallbackInfo ci) {
        if (HudAlpha.current < 1f) ci.cancel();
    }
}
