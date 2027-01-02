package fr.zenkaismputilities.compat.fast;

import fr.zenkaismputilities.render.fast.PoseMemory;
import java.util.Map;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Offset heads after a fusion or an Oozaru: the pose starts clean with the new model, for each player drawn. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.core.animation.AnimationProcessor", remap = false)
public abstract class PoseTickMixin {
    @Shadow @Final private Map<String, ?> bones;

    @Inject(method = "tickAnimation", at = @At("HEAD"), require = 0)
    private void zenkaismp$cleanPose(@Coerce Object animatable, @Coerce Object model, @Coerce Object manager, double time,
            @Coerce Object state,
                                     boolean crash, CallbackInfo ci) {
        if (!(animatable instanceof AbstractClientPlayer) || !(manager instanceof PoseMemory memory)) return;
        memory.zenkaismp$follow(bones.get("head"), time);
        // A bone still marked by a layer would never be put back in place: at the start of the computation, no mark makes sense.
        for (Object bone : bones.values()) if (bone instanceof PoseMemory.Bone marked) marked.zenkaismp$clean();
    }
}
