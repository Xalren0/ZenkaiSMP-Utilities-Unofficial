package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photo mode, time stopped: each frame of the world is the same moment. */
@Mixin(GameRenderer.class)
public abstract class PhotoFrameMixin {
    @ModifyVariable(method = "renderLevel", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float zenkaismp$moment(float partial) {
        return PhotoScene.partial(partial);
    }

    @Inject(method = "renderLevel", at = @At("HEAD"), require = 0)
    private void zenkaismp$start(float partial, long limit, PoseStack pose, CallbackInfo ci) {
        PhotoScene.draw(true);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"), require = 0)
    private void zenkaismp$end(float partial, long limit, PoseStack pose, CallbackInfo ci) {
        PhotoScene.draw(false);
    }
}
