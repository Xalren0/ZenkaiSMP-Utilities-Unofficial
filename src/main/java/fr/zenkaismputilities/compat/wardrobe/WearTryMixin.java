package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Capes;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Accessories previewed in the wardrobe (Preview), and the head accessory worn with a Doom cape (Capes). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ClientWearables", remap = false)
public abstract class WearTryMixin {
    @Shadow(remap = false) @Final private static Map<UUID, Map<String, String>> EQUIPPED;

    @Inject(method = "id", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$tried(Player player, String slot, CallbackInfoReturnable<String> cir) {
        String tried = Preview.shown(player, slot);
        if (tried == null) return;
        if (tried.isEmpty()) tried = null;
        cir.setReturnValue(PresetLogic.HEAD.equals(slot) ? Capes.hat(player, tried, zenkaismp$worn(player)) : tried);
    }

    @Inject(method = "id", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$both(Player player, String slot, CallbackInfoReturnable<String> cir) {
        if (!PresetLogic.HEAD.equals(slot)) return;
        String shown = cir.getReturnValue(), hat = Capes.hat(player, shown, zenkaismp$worn(player));
        if (hat != shown) cir.setReturnValue(hat);
    }

    /** The server sends the head accessory even when a cape brings its own hood. */
    @Unique
    private static String zenkaismp$worn(Player player) {
        String tried = Preview.hat(player);
        if (tried != null) return tried;
        Map<String, String> worn = EQUIPPED.get(player.getUUID());
        return worn == null ? null : worn.get(PresetLogic.HEAD);
    }
}
