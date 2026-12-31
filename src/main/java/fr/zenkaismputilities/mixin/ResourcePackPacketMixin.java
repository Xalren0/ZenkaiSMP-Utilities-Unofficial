package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.travel.ServerPack;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.network.protocol.common.ClientboundResourcePackPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read here: ZenkaiExtra sometimes answers by itself, before the game code. */
@Mixin(ClientboundResourcePackPacket.class)
public abstract class ResourcePackPacketMixin {
    @Inject(method = "handle(Lnet/minecraft/network/protocol/common/ClientCommonPacketListener;)V", at = @At("HEAD"), require = 0)
    private void zenkaismp$asked(ClientCommonPacketListener listener, CallbackInfo ci) {
        ServerPack.onRequest();
    }
}
