package fr.zenkaismputilities.compat.sound;

import fr.zenkaismputilities.camera.Hearing;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Sound Physics: walls and echoes are measured from the same place as the ears (Hearing). */
@Pseudo
@Mixin(targets = "com.sonicether.soundphysics.SoundPhysics", remap = false)
public abstract class WallSoundMixin {
    @Redirect(method = "evaluateEnvironment", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getPosition()Lnet/minecraft/world/phys/Vec3;", remap = true), require = 0, remap = false)
    private static Vec3 zenkaismp$hear(Camera camera) {
        return Hearing.at(camera);
    }
}
