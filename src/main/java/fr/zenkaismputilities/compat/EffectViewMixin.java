package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ShaderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Avec un shader, les effets de DragonMineZ (auras, traînée de vol, impacts...) prennent la vraie vue, inclinaison comprise. */
@Pseudo
@Mixin(targets = {
        "com.dragonminez.client.render.effects.AuraRenderer", "com.dragonminez.client.render.effects.CandyEffect",
        "com.dragonminez.client.render.effects.ClawSlashEffect", "com.dragonminez.client.render.effects.DimensionalFistEffect",
        "com.dragonminez.client.render.effects.DimensionalShatterEffect", "com.dragonminez.client.render.effects.ImpactBurstEffect",
        "com.dragonminez.client.render.effects.KiSenseAuraRenderer", "com.dragonminez.client.render.effects.RageScreamEffect",
        "com.dragonminez.client.render.effects.ShockwaveEffect", "com.dragonminez.client.render.effects.SwordSlashEffect",
        "com.dragonminez.client.render.effects.TelegraphEffect"}, remap = false)
public abstract class EffectViewMixin {
    @Inject(method = {"viewStack", "shaderpackViewStack"}, at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$view(CallbackInfoReturnable<PoseStack> cir) {
        PoseStack stack = new PoseStack();
        if (ShaderView.apply(stack)) cir.setReturnValue(stack);
    }
}
