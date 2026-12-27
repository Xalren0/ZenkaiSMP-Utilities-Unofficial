package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Notices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Missions à droite, livre et rappel « Press O » de ZenkaiExtra : s'il change, les réglages sont sans effet. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.hud.ZenkaiTrackerHud", remap = false)
public abstract class TrackerMixin {
    /** Rendre y tel quel : ce qui suit remonte, sans laisser de trou. */
    @Inject(method = "drawSection", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$quest(GuiGraphics g, Font font, Minecraft mc, int x, int y, String header,
                                        int headerColor, @Coerce Object section, @Coerce Object data,
                                        CallbackInfoReturnable<Integer> cir) {
        if (Notices.hidesQuest(headerColor)) cir.setReturnValue(y);
    }

    @Inject(method = "drawMissionsHint", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$hint(CallbackInfo ci) {
        if (Notices.hidesMissionsHint()) ci.cancel();
    }

    /** Le livre, sa touche et sa pastille ; le rappel « Press O » est dessiné par la même méthode et part avec. */
    @Inject(method = "drawBook", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$book(CallbackInfo ci) {
        if (Notices.hidesMissionsBook()) ci.cancel();
    }
}
