package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Preview;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Aura 3D essayée dans la garde-robe (Preview) ; le réglage de DragonMineZ ne change pas. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraModeState", remap = false)
public abstract class AuraModeTryMixin {
    @Inject(method = "isAura3D", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$tried(Player player, CallbackInfoReturnable<Boolean> cir) {
        String style = Preview.aura3D(player);
        if (style != null) cir.setReturnValue(!style.isEmpty());
    }

    @Inject(method = "style", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$style(Player player, CallbackInfoReturnable<String> cir) {
        String style = Preview.aura3D(player);
        if ("smooth".equals(style) || "sparking".equals(style)) cir.setReturnValue(style);
    }
}
