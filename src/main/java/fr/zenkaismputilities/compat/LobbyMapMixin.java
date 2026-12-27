package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.LobbyMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Départ vers un PNJ depuis la carte du lobby de ZenkaiExtra, pour retenir les derniers visités. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.lobbymap.LobbyMapScreen", remap = false)
public abstract class LobbyMapMixin {
    @Inject(method = "ir", at = @At("HEAD"), require = 0, remap = false)
    private void zenkaismp$left(CallbackInfo ci) {
        LobbyMap.left(this);
    }
}
