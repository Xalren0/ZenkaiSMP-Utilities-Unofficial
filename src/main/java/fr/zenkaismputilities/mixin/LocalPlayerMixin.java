package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.Favorites;
import fr.zenkaismputilities.HandRefill;
import fr.zenkaismputilities.KaiokenView;
import fr.zenkaismputilities.VaultRun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Un favori ne se jette pas ; un objet jeté exprès n'est pas remplacé dans la main ; le Kaioken ne fait pas rougir le corps. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    /** Le serveur ferme un coffre ouvert en coulisse : sans ça, le chat se fermait aussi, et les lettres suivantes ouvraient des menus. */
    @Inject(method = "clientSideCloseContainer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"), cancellable = true, require = 0)
    private void zenkaismp$close(CallbackInfo ci) {
        if (VaultRun.keepsScreen(Minecraft.getInstance().screen)) ci.cancel();
    }

    /** Vie prise par le Kaioken : le compte de vie est déjà à jour ici, seul le corps rouge est sauté. */
    @Inject(method = "hurtTo", at = @At(value = "FIELD", target = "Lnet/minecraft/client/player/LocalPlayer;hurtDuration:I", opcode = Opcodes.PUTFIELD), cancellable = true, require = 0)
    private void zenkaismp$hurt(float health, CallbackInfo ci) {
        if (KaiokenView.calmLoss((LocalPlayer) (Object) this)) ci.cancel();
    }

    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$drop(boolean all, CallbackInfoReturnable<Boolean> cir) {
        if (Favorites.keeps(((LocalPlayer) (Object) this).getMainHandItem())) {
            cir.setReturnValue(false);
            return;
        }
        HandRefill.dropped();
    }
}
