package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.HairWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Les cheveux d'un joueur ne changent jamais pendant qu'un autre cœur les calcule. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.hair.HairEntityState", remap = false)
public abstract class HairStateMixin implements HairWork.State {
    @Unique private HairWork zenkaismp$work;

    @Override
    public HairWork zenkaismp$hair() {
        return zenkaismp$work;
    }

    @Override
    public void zenkaismp$hair(HairWork work) {
        zenkaismp$work = work;
    }

    @Inject(method = {"updatePoses", "invalidateSimulation"}, at = @At("HEAD"), remap = false)
    private void zenkaismp$settle(CallbackInfo ci) {
        if (zenkaismp$work != null) HairWork.settle(this);
    }

    @Inject(method = "colliders", at = @At("HEAD"), remap = false)
    private void zenkaismp$settleBody(CallbackInfoReturnable<Object> cir) {
        if (zenkaismp$work != null) HairWork.settle(this);
    }
}
