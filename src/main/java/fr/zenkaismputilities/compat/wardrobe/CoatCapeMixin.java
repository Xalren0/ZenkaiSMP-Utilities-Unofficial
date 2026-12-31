package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Coat;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Cape over a coat: its cloth avoids it (Coat). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.CapaDesenho", remap = false)
public abstract class CoatCapeMixin {
    @Inject(method = "desenhar", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$coat(AbstractClientPlayer player, String cape, @Coerce Object pose, MultiBufferSource buffers, int light,
            int overlay, float partial, boolean aura, @Coerce Object mask, CallbackInfo ci) {
        Coat.wear(player, pose);
    }
}
