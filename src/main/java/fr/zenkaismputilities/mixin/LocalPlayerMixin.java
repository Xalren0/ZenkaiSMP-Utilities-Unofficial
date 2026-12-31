package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.item.Favorites;
import fr.zenkaismputilities.item.HandRefill;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.render.KaiokenView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A favourite cannot be thrown; an item thrown on purpose is not replaced in hand; the Kaioken does not turn the body red. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    /** The server closes a chest opened behind the scenes: without this, the chat closed too, and the next letters opened menus. */
    @Inject(method = "clientSideCloseContainer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"),
            cancellable = true, require = 0)
    private void zenkaismp$close(CallbackInfo ci) {
        if (VaultRun.keepsScreen(Minecraft.getInstance().screen)) ci.cancel();
    }

    /** Life taken by the Kaioken: the life count is already up to date here, only the red body is skipped. */
    @Inject(method = "hurtTo", at = @At(value = "FIELD", target = "Lnet/minecraft/client/player/LocalPlayer;hurtDuration:I",
            opcode = Opcodes.PUTFIELD), cancellable = true, require = 0)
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
