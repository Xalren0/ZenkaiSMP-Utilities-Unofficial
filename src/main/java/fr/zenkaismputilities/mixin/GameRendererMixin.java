package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.CameraController;
import fr.zenkaismputilities.FarmFocus;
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

/** Caméra sans tremblement (saute les mouvements du jeu, sans toucher à ses réglages) et farm en arrière-plan. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** Le menu qui s'ouvre quand la fenêtre passe derrière arrêterait l'autoclick des farms. */
    @Redirect(method = "render", require = 0, at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/Options;pauseOnLostFocus:Z"))
    private boolean zenkaismp$farm(Options options) {
        return options.pauseOnLostFocus && !FarmFocus.active();
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$steadyWalk(PoseStack pose, float partialTick, CallbackInfo ci) {
        if (CameraController.steady()) ci.cancel();
    }

    /** La même méthode penche aussi la caméra à la mort : ce n'est pas une secousse, on la laisse. */
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$steadyHit(PoseStack pose, float partialTick, CallbackInfo ci) {
        if (CameraController.steady() && !(Minecraft.getInstance().getCameraEntity() instanceof LivingEntity living
                && living.isDeadOrDying())) ci.cancel();
    }
}
