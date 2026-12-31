package fr.zenkaismputilities.compat.hud;

import fr.zenkaismputilities.hud.Announce;
import net.minecraftforge.client.event.RenderGuiEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Region name, large at the top of the screen: follows the announcement settings. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.mundovivo.RegiaoAvisoHud", remap = false)
public abstract class RegionMixin {
    @Inject(method = "desenhar", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$begin(RenderGuiEvent.Post event, CallbackInfo ci) {
        if (!Announce.begin(event.getGuiGraphics(), 0.2)) ci.cancel();
    }

    @Inject(method = "desenhar", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$end(RenderGuiEvent.Post event, CallbackInfo ci) {
        Announce.end(event.getGuiGraphics());
    }
}
