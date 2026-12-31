package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.BuyConfirm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Achat au marché du serveur : un prix élevé attend la confirmation du joueur (BuyConfirm). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.market.MarketClient", remap = false)
public abstract class MarketBuyMixin {
    @Inject(method = "buy(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$sure(String listing, CallbackInfo ci) {
        if (BuyConfirm.holds(listing)) ci.cancel();
    }
}
