package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.travel.ServerPack;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/common/ServerboundResourcePackPacket$Action;)V", at = @At("HEAD"), require = 0)
    private void zenkaismp$declined(ServerboundResourcePackPacket.Action action, CallbackInfo ci) {
        if (action == ServerboundResourcePackPacket.Action.DECLINED) ServerPack.onDecline();
    }
}
