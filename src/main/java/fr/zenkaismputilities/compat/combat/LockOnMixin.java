package fr.zenkaismputilities.compat.combat;

import fr.zenkaismputilities.camera.LockView;
import fr.zenkaismputilities.combat.LockKey;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** DragonMineZ lock-on: its key is read by LockKey, which then calls its own methods. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.LockOnEvent", remap = false)
public abstract class LockOnMixin {
    @Inject(method = "toggleLock", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$key(CallbackInfo ci) {
        if (LockKey.replaces()) ci.cancel();
    }

    @Inject(method = "onClientTick", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$check(CallbackInfo ci) {
        LockKey.checking(true);
    }

    @Inject(method = "onClientTick", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$checked(CallbackInfo ci) {
        LockKey.checking(false);
    }

    @Inject(method = "onRenderTick", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$turn(TickEvent.RenderTickEvent event, CallbackInfo ci) {
        if (LockView.steers(event)) ci.cancel();
    }

    @Inject(method = "unlock", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$lost(CallbackInfo ci) {
        if (LockKey.unlocking()) ci.cancel();
    }

    @Inject(method = "findTargetInFront", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$near(Player player, double range, @Coerce Object stats,
            CallbackInfoReturnable<Optional<LivingEntity>> cir) {
        LivingEntity exact = cir.getReturnValue().orElse(null), best = LockKey.choose(player, range, stats, exact);
        if (best != exact) cir.setReturnValue(Optional.of(best));
    }
}
