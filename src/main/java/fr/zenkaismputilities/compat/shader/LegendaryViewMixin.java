package fr.zenkaismputilities.compat.shader;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.ShaderView;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Same correction for the ZenkaiExtra legendary aura: its two rotations give the real view. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.legendary.VfxLendario", remap = false)
public abstract class LegendaryViewMixin {
    @Redirect(method = "desenhar", require = 0, remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V"))
    private static void zenkaismp$view(PoseStack stack, Quaternionf turn) {
        if (!ShaderView.apply(stack)) stack.mulPose(turn);
    }
}
