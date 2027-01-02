package fr.zenkaismputilities.compat.form;

import fr.zenkaismputilities.form.FormLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;

/** Arm in first person. The ki weapon it holds keeps the colour of the real form. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.DMZRenderHand", remap = false)
public abstract class LookHandMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$begin(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm,
            ModelPart sleeve,
                                 CallbackInfo ci) {
        FormLook.begin(player);
        FormLook.paint();
    }

    @Inject(method = "renderHand", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$end(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm,
            ModelPart sleeve,
                               CallbackInfo ci) {
        FormLook.end();
    }
}
