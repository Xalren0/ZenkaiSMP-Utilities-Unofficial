package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.session.SleepMode;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sleep mode: nobody sees the particles, no new one is computed. */
@Mixin(ParticleEngine.class)
public abstract class SleepParticleMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$none(Particle particle, CallbackInfo ci) {
        if (SleepMode.asleep()) ci.cancel();
    }
}
