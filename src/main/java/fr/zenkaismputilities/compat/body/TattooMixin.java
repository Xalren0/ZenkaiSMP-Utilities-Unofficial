package fr.zenkaismputilities.compat.body;

import fr.zenkaismputilities.body.BodyDraw;
import java.util.function.BiConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tattoos of the mod: after the one of the server, or in its place. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.util.SkinGathererProvider", remap = false)
public abstract class TattooMixin {
    @Inject(method = "gatherTattooLayers", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$instead(AbstractClientPlayer player, @Coerce Object stats, float partialTick, BiConsumer<Object, Object> layer,
            CallbackInfo ci) {
        if (!BodyDraw.alone(player)) return;
        BodyDraw.tattoos(player, stats, layer);
        ci.cancel();
    }

    @Inject(method = "gatherTattooLayers", at = @At("RETURN"), require = 0, remap = false)
    private void zenkaismp$after(AbstractClientPlayer player, @Coerce Object stats, float partialTick, BiConsumer<Object, Object> layer,
            CallbackInfo ci) {
        BodyDraw.tattoos(player, stats, layer);
    }
}
