package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.FreeLook;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** En vue libre, la souris ne tourne plus le personnage. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void zenkaismp$freeLook(double yaw, double pitch, CallbackInfo ci) {
        if (FreeLook.capture((Entity) (Object) this, yaw, pitch)) ci.cancel();
    }
}
