package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.travel.ServerPack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
    @Inject(method = "startConnecting", at = @At("HEAD"), cancellable = true, require = 0)
    private static void zenkaismp$connect(Screen parent, Minecraft mc, ServerAddress address, ServerData server,
                                          boolean quickPlay, CallbackInfo ci) {
        if (!(mc.screen instanceof ConnectScreen) && ServerPack.onConnect(address, server,
                () -> ConnectScreen.startConnecting(parent, mc, address, server, quickPlay))) ci.cancel();
    }
}
