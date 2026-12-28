package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ShaderView;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Contour des auras : même vue que l'aura. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraBorderRenderer", remap = false)
public abstract class BorderViewMixin {
    @Inject(method = "viewMatrix", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$view(Minecraft mc, PoseStack pose, CallbackInfoReturnable<Matrix4f> cir) {
        PoseStack stack = new PoseStack();
        if (ShaderView.apply(stack)) cir.setReturnValue(new Matrix4f(stack.last().pose()));
    }
}
