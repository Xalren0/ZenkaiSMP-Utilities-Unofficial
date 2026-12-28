package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.FreeLook;
import fr.zenkaismputilities.Preview;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vue libre : la tête choisie n'existe que le temps du dessin, quel que soit le modèle du personnage. */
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
