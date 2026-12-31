package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.render.fast.FreeMove;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks out the particle tick for FreeMove. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void zenkaismp$start(CallbackInfo ci) {
        FreeMove.tick(true);
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void zenkaismp$stop(CallbackInfo ci) {
        FreeMove.tick(false);
    }
}
