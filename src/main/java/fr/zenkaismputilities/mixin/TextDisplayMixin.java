package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.TextPanels;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Text panels drawn after the auras, so as not to cut them any more. */
@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public abstract class TextDisplayMixin {
    @Inject(method = "renderInner(Lnet/minecraft/world/entity/Display$TextDisplay;Lnet/minecraft/world/entity/Display$TextDisplay$TextRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$later(Display.TextDisplay entity, Display.TextDisplay.TextRenderState state, PoseStack pose,
    MultiBufferSource source,
                                 int light, float partial, CallbackInfo ci) {
        if (TextPanels.later((DisplayRenderer.TextDisplayRenderer) (Object) this, entity, state, pose, light, partial)) ci.cancel();
    }
}
