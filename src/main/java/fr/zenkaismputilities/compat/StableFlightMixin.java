package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.StableFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vol du mode recherche de DragonMineZ : voir StableFlight. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.events.FlySkillEvent", remap = false)
public abstract class StableFlightMixin {
    @Shadow(remap = false) private static int verticalHover;
    @Shadow(remap = false) private static Vec3 flightVector;

    /** Premier Vec3 gardé par la méthode : la direction du regard. */
    @ModifyVariable(method = "handleFlightMovement", at = @At("STORE"), ordinal = 0, require = 0, remap = false)
    private static Vec3 zenkaismp$flat(Vec3 look, LocalPlayer player, int level, boolean restricted) {
        return StableFlight.forward(player, look);
    }

    @Inject(method = "handleFlightMovement", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$moved(LocalPlayer player, int level, boolean restricted, CallbackInfo ci) {
        StableFlight.moved(player, flightVector, restricted);
    }

    @Inject(method = "handleHovering", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$hover(LocalPlayer player, boolean up, boolean down, CallbackInfo ci) {
        StableFlight.hover(player, verticalHover, up, down);
    }
}
