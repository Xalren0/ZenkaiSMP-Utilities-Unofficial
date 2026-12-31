package fr.zenkaismputilities.compat.hud;

import fr.zenkaismputilities.hud.Announce;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Invasion banner across the screen: follows the announcement settings. Its counter does not change. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.invasao.InvasaoHud", remap = false)
public abstract class InvasionMixin {
    @Inject(method = "faixa", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$begin(GuiGraphics g, Font font, int w, int h, CallbackInfo ci) {
        if (!Announce.begin(g, 0.24)) ci.cancel();
    }

    @Inject(method = "faixa", at = @At("RETURN"), require = 0, remap = false)
    private static void zenkaismp$end(GuiGraphics g, Font font, int w, int h, CallbackInfo ci) {
        Announce.end(g);
    }
}
