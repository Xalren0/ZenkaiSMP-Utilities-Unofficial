package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.FreeLook;
import fr.zenkaismputilities.SpellWheel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** En vue libre ou pendant un geste de la roue des techniques, la souris ne tourne plus le personnage. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void zenkaismp$freeLook(double yaw, double pitch, CallbackInfo ci) {
        if (SpellWheel.capture((Entity) (Object) this, yaw, pitch) || FreeLook.capture((Entity) (Object) this, yaw, pitch)) ci.cancel();
    }
}
