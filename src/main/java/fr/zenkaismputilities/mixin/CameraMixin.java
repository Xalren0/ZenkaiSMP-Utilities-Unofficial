package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.CameraController;
import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.camera.PhotoMode;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 1500)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void zenkaismp$place(BlockGetter level, Entity entity, boolean detached,
                                 boolean mirrored, float partialTick, CallbackInfo ci) {
        if (FreeLook.active()) setRotation(FreeLook.yaw(), FreeLook.pitch());
        if (PhotoMode.active()) setRotation(PhotoMode.yaw(), PhotoMode.pitch());
        Vec3 position = CameraController.position((Camera) (Object) this, entity, partialTick);
        if (position != null) {
            setPosition(position);
        }
    }
}
