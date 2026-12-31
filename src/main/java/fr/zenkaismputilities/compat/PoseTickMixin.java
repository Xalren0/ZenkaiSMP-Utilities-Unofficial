package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.PoseMemory;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Têtes décalées après une fusion ou un Oozaru : la pose repart propre avec le nouveau modèle, à chaque joueur dessiné. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.core.animation.AnimationProcessor", remap = false)
public abstract class PoseTickMixin {
    @Shadow @Final private Map<String, ?> bones;

    @Inject(method = "tickAnimation", at = @At("HEAD"), require = 0)
    private void zenkaismp$cleanPose(@Coerce Object animatable, @Coerce Object model, @Coerce Object manager, double time, @Coerce Object state,
                                     boolean crash, CallbackInfo ci) {
        if (!(animatable instanceof AbstractClientPlayer) || !(manager instanceof PoseMemory memory)) return;
        memory.zenkaismp$follow(bones.get("head"), time);
        // Un os encore marqué par un calque ne serait jamais remis à sa place : au début du calcul, aucune marque n'a de sens.
        for (Object bone : bones.values()) if (bone instanceof PoseMemory.Bone marked) marked.zenkaismp$clean();
    }
}
