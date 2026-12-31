package fr.zenkaismputilities.compat.server;

import fr.zenkaismputilities.market.BuyConfirm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Purchase on the server market: a high price waits for the player's confirmation (BuyConfirm). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.market.MarketClient", remap = false)
public abstract class MarketBuyMixin {
    @Inject(method = "buy(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$sure(String listing, CallbackInfo ci) {
        if (BuyConfirm.holds(listing)) ci.cancel();
    }
}
