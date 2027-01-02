package fr.zenkaismputilities.compat.emote;

import fr.zenkaismputilities.emote.EmotePose;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Body of DragonMineZ: the emote goes over the finished pose of this frame. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.model.DMZPlayerModel", remap = false)
public abstract class EmoteBodyMixin {
    @Inject(method = "setCustomAnimations(Lnet/minecraft/client/player/AbstractClientPlayer;"
            + "JLsoftware/bernie/geckolib/core/animation/AnimationState;)V", at = @At("RETURN"), require = 0)
    private void zenkaismp$emote(AbstractClientPlayer player, long id, @Coerce Object state, CallbackInfo ci) {
        EmotePose.apply(this, player);
    }
}
