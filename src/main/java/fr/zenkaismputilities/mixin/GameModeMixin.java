package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.item.Favorites;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** All inventory clicks go through here, whatever the menu: a favourite is never thrown away. */
@Mixin(MultiPlayerGameMode.class)
public abstract class GameModeMixin {
    @Inject(method = "handleInventoryMouseClick", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$keep(int container, int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        if (player.containerMenu.containerId == container && Favorites.blocks(slot, type, player.containerMenu)) ci.cancel();
    }

    @Inject(method = "handleCreativeModeItemDrop", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$keepCreative(ItemStack stack, CallbackInfo ci) {
        if (Favorites.keeps(stack)) ci.cancel();
    }
}
