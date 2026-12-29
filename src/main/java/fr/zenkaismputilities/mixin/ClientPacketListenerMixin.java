package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.Dungeons;
import fr.zenkaismputilities.Homes;
import fr.zenkaismputilities.NightKeep;
import fr.zenkaismputilities.Quick;
import fr.zenkaismputilities.Rift;
import fr.zenkaismputilities.Wardrobe;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Commandes envoyées par le joueur, écrites ou cliquées : /sethome et /delhome changent la liste de la roue. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "sendCommand", at = @At("HEAD"), require = 0)
    private void zenkaismp$command(String command, CallbackInfo ci) {
        NightKeep.sent(command);
        Homes.sent(command);
        Wardrobe.sent(command);
        Dungeons.sent(command);
        Rift.sent(command);
    }

    @Inject(method = "sendUnsignedCommand", at = @At("HEAD"), require = 0, cancellable = true)
    private void zenkaismp$clicked(String command, CallbackInfoReturnable<Boolean> cir) {
        if (Quick.clicked(command)) {
            cir.setReturnValue(true);
            return;
        }
        NightKeep.sent(command);
        Homes.sent(command);
        Wardrobe.sent(command);
        Dungeons.sent(command);
        Rift.sent(command);
    }
}
