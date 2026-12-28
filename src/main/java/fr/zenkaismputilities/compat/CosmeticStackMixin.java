package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Skins;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Armure cosmétique lue par DragonMineZ pour tous ses dessins d'armure : la tenue choisie la remplace (Skins). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.render.compat.CosmeticArmorCompat", remap = false)
public abstract class CosmeticStackMixin {
    @Inject(method = "getCosmeticStack", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$skin(Player player, EquipmentSlot slot, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack shown = cir.getReturnValue(), piece = Skins.piece(player, slot, shown);
        if (piece != shown) cir.setReturnValue(piece);
    }
}
