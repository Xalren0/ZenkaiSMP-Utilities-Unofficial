package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.Dungeons;
import fr.zenkaismputilities.Homes;
import fr.zenkaismputilities.Looks;
import fr.zenkaismputilities.NightKeep;
import fr.zenkaismputilities.Quick;
import fr.zenkaismputilities.Rift;
import fr.zenkaismputilities.Wardrobe;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Commandes envoyées par le joueur, écrites ou cliquées (/sethome et /delhome changent la liste de la roue), et skins reçus. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    /** Skins des autres joueurs du mod : chaque code compte, même quand deux arrivent d'un coup. */
    @Inject(method = "handleSetEntityData", at = @At("TAIL"), require = 0)
    private void zenkaismp$parts(ClientboundSetEntityDataPacket packet, CallbackInfo ci) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null && level.getEntity(packet.id()) instanceof Player player) Looks.heard(player);
    }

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
