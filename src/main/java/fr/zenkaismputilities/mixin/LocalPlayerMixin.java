package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.Favorites;
import fr.zenkaismputilities.HandRefill;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Un favori ne se jette pas ; un objet jeté exprès n'est pas remplacé dans la main. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$drop(boolean all, CallbackInfoReturnable<Boolean> cir) {
        if (Favorites.keeps(((LocalPlayer) (Object) this).getMainHandItem())) {
            cir.setReturnValue(false);
            return;
        }
        HandRefill.dropped();
    }
}
