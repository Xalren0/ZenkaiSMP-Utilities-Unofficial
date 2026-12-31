package fr.zenkaismputilities.compat.aura;

import fr.zenkaismputilities.render.KaiokenView;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Kaioken aura, first and third person: DragonMineZ no longer counts it, the aura of the base form stays. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.effects.AuraRenderer", remap = false)
public abstract class KaiokenAuraMixin {
    @Redirect(method = "getAuraLayers",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z"),
            require = 0, remap = false)
    private static boolean zenkaismp$layers(@Coerce Object sheet, Player player, @Coerce Object stats, float partialTick, boolean solid) {
        return KaiokenView.auraStack(sheet, stats);
    }

    @Redirect(method = "getAuraLayers",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Status;isActionCharging()Z"), require = 0, remap = false)
    private static boolean zenkaismp$charge(@Coerce Object status, Player player, @Coerce Object stats, float partialTick, boolean solid) {
        return KaiokenView.charging(status) && !KaiokenView.hidesCharge(stats);
    }

    @Redirect(method = "getAuraScale",
            at = @At(value = "INVOKE", target = "Lcom/dragonminez/common/stats/character/Character;hasActiveStackForm()Z"),
            require = 0, remap = false)
    private static boolean zenkaismp$size(@Coerce Object sheet, Player player, @Coerce Object stats) {
        return KaiokenView.auraStack(sheet, stats);
    }
}
