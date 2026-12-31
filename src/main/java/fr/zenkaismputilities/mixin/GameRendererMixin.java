package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.camera.CameraController;
import fr.zenkaismputilities.combat.FarmFocus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shake-free camera (skips the game movements, without touching its settings) and background farming. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** The menu that opens when the window goes behind would stop the farm autoclick. */
    @Redirect(method = "render", require = 0, at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/Options;pauseOnLostFocus:Z"))
    private boolean zenkaismp$farm(Options options) {
        return options.pauseOnLostFocus && !FarmFocus.active();
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$steadyWalk(PoseStack pose, float partialTick, CallbackInfo ci) {
        if (CameraController.steady()) ci.cancel();
    }

    /** The same method also tilts the camera on death: this is not shaking, it is left alone. */
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$steadyHit(PoseStack pose, float partialTick, CallbackInfo ci) {
        if (CameraController.calm() && !(Minecraft.getInstance().getCameraEntity() instanceof LivingEntity living
                && living.isDeadOrDying())) ci.cancel();
    }
}
