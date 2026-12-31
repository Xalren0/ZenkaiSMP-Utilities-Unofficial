package fr.zenkaismputilities.compat.shader;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.ShaderView;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** End of the frame with a shader: the fading trail, the fusion flash and the explosions were drawn with the projection as the view. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.PlayerEffectsRenderHandler", remap = false)
public abstract class EffectStageMixin {
    @Redirect(method = "renderEffects", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraftforge/client/event/RenderLevelStageEvent;getPoseStack()Lcom/mojang/blaze3d/vertex/PoseStack;"))
    private static PoseStack zenkaismp$stage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return event.getPoseStack();
        PoseStack stack = new PoseStack();
        return ShaderView.apply(stack) ? stack : event.getPoseStack();
    }
}
