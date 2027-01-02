package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.wardrobe.Skins;
import net.minecraft.client.Options;
import net.minecraft.server.level.ClientInformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Player settings sent by the game: the chosen outfit is added to them (Skins). */
@Mixin(Options.class)
public abstract class OptionsMixin {
    @Inject(method = "buildPlayerInformation", at = @At("RETURN"), cancellable = true, require = 0)
    private void zenkaismp$skins(CallbackInfoReturnable<ClientInformation> cir) {
        ClientInformation info = cir.getReturnValue();
        int parts = Skins.parts(info.modelCustomisation());
        if (parts != info.modelCustomisation()) cir.setReturnValue(new ClientInformation(info.language(), info.viewDistance(),
                info.chatVisibility(),
                info.chatColors(), parts, info.mainHand(), info.textFilteringEnabled(), info.allowsListing()));
    }
}
