package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.Ambience;
import fr.zenkaismputilities.camera.PhotoScene;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photo mode, time stopped: the particles hang in the air, and no other comes. */
@Mixin(ParticleEngine.class)
public abstract class PhotoParticleMixin {
    @Inject(method = "tickParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$hang(Particle particle, CallbackInfo ci) {
        if (PhotoScene.frozen()) ci.cancel();
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$none(Particle particle, CallbackInfo ci) {
        if (PhotoScene.frozen() && !(particle instanceof Ambience.Speck)) ci.cancel();
    }
}
