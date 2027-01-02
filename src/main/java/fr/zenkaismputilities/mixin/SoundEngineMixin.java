package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.camera.Hearing;
import net.minecraft.client.Camera;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Where the game listens from. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Redirect(method = "updateSource", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getPosition()Lnet/minecraft/world/phys/Vec3;"), require = 0)
    private Vec3 zenkaismp$hear(Camera camera) {
        return Hearing.listen(camera);
    }
}
