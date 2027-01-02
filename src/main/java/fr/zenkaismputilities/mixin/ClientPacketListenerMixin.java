package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.wardrobe.WardrobeList;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.market.Pay;
import fr.zenkaismputilities.tips.ChatPages;
import fr.zenkaismputilities.travel.Dungeons;
import fr.zenkaismputilities.travel.Homes;
import fr.zenkaismputilities.travel.NightKeep;
import fr.zenkaismputilities.travel.Rift;
import fr.zenkaismputilities.wardrobe.Looks;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Commands sent by the player, written or clicked (/sethome and /delhome change the list of the wheel), and skins received. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    /** Skins of the other players of the mod: each code counts, even when two arrive at once. */
    @Inject(method = "handleSetEntityData", at = @At("TAIL"), require = 0)
    private void zenkaismp$parts(ClientboundSetEntityDataPacket packet, CallbackInfo ci) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null && level.getEntity(packet.id()) instanceof Player player) Looks.heard(player);
    }

    @Inject(method = "sendCommand", at = @At("HEAD"), require = 0, cancellable = true)
    private void zenkaismp$command(String command, CallbackInfo ci) {
        String full = Pay.instead(command);
        if (full != null) {
            ci.cancel();
            if (!full.isEmpty()) ((ClientPacketListener) (Object) this).sendCommand(full);
            return;
        }
        NightKeep.sent(command);
        Homes.sent(command);
        WardrobeList.sent(command);
        Dungeons.sent(command);
        Rift.sent(command);
    }

    @Inject(method = "sendUnsignedCommand", at = @At("HEAD"), require = 0, cancellable = true)
    private void zenkaismp$clicked(String command, CallbackInfoReturnable<Boolean> cir) {
        if (Quick.clicked(command) || ChatPages.clicked(command)) {
            cir.setReturnValue(true);
            return;
        }
        String full = Pay.instead(command);
        if (full != null) {
            cir.setReturnValue(full.isEmpty() || ((ClientPacketListener) (Object) this).sendUnsignedCommand(full));
            return;
        }
        NightKeep.sent(command);
        Homes.sent(command);
        WardrobeList.sent(command);
        Dungeons.sent(command);
        Rift.sent(command);
    }
}
