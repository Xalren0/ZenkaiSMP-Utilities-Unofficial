package fr.zenkaismputilities.compat.body;

import fr.zenkaismputilities.body.BodyDraw;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Head of a character made wider or thinner. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.model.DMZPlayerModel", remap = false)
public abstract class BodyPoseMixin {
    @Inject(method = "setCustomAnimations(Lnet/minecraft/client/player/AbstractClientPlayer;JLsoftware/bernie/geckolib/core/animation/AnimationState;)V",
            at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$posed(AbstractClientPlayer player, long id, @Coerce Object state, CallbackInfo ci) {
        BodyDraw.posed(this, player);
    }
}
