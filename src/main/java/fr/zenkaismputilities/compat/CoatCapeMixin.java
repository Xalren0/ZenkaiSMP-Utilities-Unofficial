package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Coat;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;

/** Cape par-dessus un manteau : son tissu l'évite (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaDesenho", remap = false)
public abstract class CoatCapeMixin {
    @Inject(method = "desenhar", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$coat(AbstractClientPlayer player, String cape, @Coerce Object pose, MultiBufferSource buffers, int light, int overlay, float partial, boolean aura, @Coerce Object mask, CallbackInfo ci) {
        Coat.wear(player, pose);
    }
}
