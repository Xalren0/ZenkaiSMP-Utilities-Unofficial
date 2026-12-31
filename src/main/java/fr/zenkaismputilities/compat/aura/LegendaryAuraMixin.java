package fr.zenkaismputilities.compat.aura;

import fr.zenkaismputilities.render.AuraView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ZenkaiExtra legendary form: it draws its aura and rocks itself. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.legendary.VfxLendario", remap = false)
public abstract class LegendaryAuraMixin {
    @Inject(method = "pedras", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$rocks(Minecraft mc, @Coerce Object frame, MultiBufferSource.BufferSource buffers, Player player,
                                        @Coerce Object effect, CallbackInfo ci) {
        if (AuraView.noRocks(player) || AuraView.hidden(player)) ci.cancel();
    }

    @Inject(method = "jogador", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$aura(Minecraft mc, @Coerce Object frame, MultiBufferSource.BufferSource buffers, Player player,
                                       @Coerce Object effect, boolean charging, float since, boolean still, CallbackInfo ci) {
        if (AuraView.hidden(player)) ci.cancel();
    }
}
