package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Shops;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tenues vendues, lues à l'ouverture de /dungeonshop et /gemshop pour la garde-robe. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.ClientMenuHandler", remap = false)
public abstract class ShopReadMixin {
    @Inject(method = "openDungeonShop", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$dungeon(@Coerce Object message, CallbackInfo ci) {
        Shops.dungeon(message);
    }

    @Inject(method = "openGemShop", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$gems(@Coerce Object message, CallbackInfo ci) {
        Shops.gems(message);
    }
}
