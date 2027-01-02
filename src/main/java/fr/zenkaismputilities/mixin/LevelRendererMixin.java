package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.render.fast.AuraCrowd;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** World entities: start of each one and end of the last one (AuraCrowd). */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderEntity", at = @At("HEAD"))
    private void zenkaismp$entity(Entity entity, double x, double y, double z, float partial, PoseStack pose,
            MultiBufferSource buffers, CallbackInfo ci) {
        AuraCrowd.entity(entity);
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endLastBatch()V", ordinal = 0))
    private void zenkaismp$over(PoseStack pose, float partial, long limit, boolean outline, Camera camera, GameRenderer game,
    LightTexture light,
            Matrix4f projection, CallbackInfo ci) {
        AuraCrowd.over();
    }
}
