package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.CharacterMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Menu du personnage : sans la carte de ZenkaiExtra, DragonMineZ dessine lui-même le personnage, qui suit la souris (CharacterMenu). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.esc.MenuTabletPortrait", remap = false)
public abstract class MenuCardMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$free(CallbackInfoReturnable<Boolean> cir) {
        if (CharacterMenu.free(this)) cir.setReturnValue(false);
    }
}
