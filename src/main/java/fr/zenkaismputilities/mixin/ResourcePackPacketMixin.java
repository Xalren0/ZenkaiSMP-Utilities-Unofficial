package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.ServerPack;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.network.protocol.common.ClientboundResourcePackPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lu ici : ZenkaiExtra répond parfois lui-même, avant le code du jeu. */
@Mixin(ClientboundResourcePackPacket.class)
public abstract class ResourcePackPacketMixin {
    @Inject(method = "handle(Lnet/minecraft/network/protocol/common/ClientCommonPacketListener;)V", at = @At("HEAD"), require = 0)
    private void zenkaismp$asked(ClientCommonPacketListener listener, CallbackInfo ci) {
        ServerPack.onRequest();
    }
}
