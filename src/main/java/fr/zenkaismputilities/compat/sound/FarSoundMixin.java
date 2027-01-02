package fr.zenkaismputilities.compat.sound;

import fr.zenkaismputilities.camera.Hearing;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sound Physics looks for walls block by block, from the sound to the camera. On joining a world, the camera is still at the old place
 * until the first frame: with sounds thousands of blocks from it, each one took a second, new ones kept coming, and that first frame
 * never came. A sound this far cannot be heard: no echo is computed for it.
 */
@Pseudo
@Mixin(targets = "com.sonicether.soundphysics.SoundPhysics", remap = false)
public abstract class FarSoundMixin {
    private static final double FAR = 512;

    @Inject(method = "processSound(IDDDLnet/minecraft/sounds/SoundSource;Ljava/lang/String;Z)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"),
            cancellable = true, require = 0, remap = false)
    private static void zenkaismp$tooFar(int source, double x, double y, double z, SoundSource category, String sound, boolean only,
            CallbackInfoReturnable<Vec3> cir) {
        Vec3 ears = Hearing.at(Minecraft.getInstance().gameRenderer.getMainCamera());
        if (ears.distanceToSqr(x, y, z) > FAR * FAR) cir.setReturnValue(null);
    }
}
