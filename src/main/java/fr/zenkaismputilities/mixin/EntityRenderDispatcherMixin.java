package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.wardrobe.Preview;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Free look: the chosen head only exists while drawing, whatever the character's model. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void zenkaismp$turnHead(Entity entity, double x, double y, double z, float yaw, float partialTick,
                                    PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        FreeLook.poseHead(entity);
        Preview.take(entity);
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void zenkaismp$restoreHead(Entity entity, double x, double y, double z, float yaw, float partialTick,
                                       PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        FreeLook.restoreHead(entity);
        Preview.giveBack();
    }
}
