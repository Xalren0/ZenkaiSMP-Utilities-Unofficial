package fr.zenkaismputilities.compat.server;

import fr.zenkaismputilities.travel.LobbyMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Departure to an NPC from the ZenkaiExtra lobby map, to remember the last ones visited. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.lobbymap.LobbyMapScreen", remap = false)
public abstract class LobbyMapMixin {
    @Inject(method = "ir", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$left(CallbackInfo ci) {
        LobbyMap.left(this);
    }
}
