package fr.zenkaismputilities.compat.sound;

import fr.zenkaismputilities.camera.Hearing;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Voice chat has its own ears: same place as those of the game (Hearing). */
@Pseudo
@Mixin(targets = "de.maxhenkel.voicechat.voice.client.speaker.ALSpeakerBase", remap = false)
public abstract class VoicePlaceMixin {
    @Redirect(method = "setPositionSync", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getPosition()Lnet/minecraft/world/phys/Vec3;", remap = true), require = 0, remap = false)
    private Vec3 zenkaismp$hear(Camera camera) {
        return Hearing.at(camera);
    }
}
