package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photo mode, time stopped: the others stay where they were. They join their real place when time goes on. */
@Mixin(ClientLevel.class)
public abstract class PhotoStillMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$wait(Entity entity, CallbackInfo ci) {
        if (PhotoScene.waits(entity)) ci.cancel();
    }
}
