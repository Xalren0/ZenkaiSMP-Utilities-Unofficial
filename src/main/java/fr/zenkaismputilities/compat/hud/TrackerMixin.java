package fr.zenkaismputilities.compat.hud;

import fr.zenkaismputilities.hud.Notices;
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

/** Missions on the right, book and "Press O" reminder of ZenkaiExtra: if it changes, the settings have no effect. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.hud.ZenkaiTrackerHud", remap = false)
public abstract class TrackerMixin {
    /** Return y as is: what follows moves up, without leaving a gap. */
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

    /** The book, its key and its dot; the "Press O" reminder is drawn by the same method and goes with it. */
    @Inject(method = "drawBook", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$book(CallbackInfo ci) {
        if (Notices.hidesMissionsBook()) ci.cancel();
    }
}
