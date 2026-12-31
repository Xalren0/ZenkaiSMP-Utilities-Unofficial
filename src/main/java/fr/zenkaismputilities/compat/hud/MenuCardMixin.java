package fr.zenkaismputilities.compat.hud;

import fr.zenkaismputilities.hud.CharacterMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Character menu: without the ZenkaiExtra card, DragonMineZ draws the character itself, and it follows the mouse (CharacterMenu). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.esc.MenuTabletPortrait", remap = false)
public abstract class MenuCardMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$free(CallbackInfoReturnable<Boolean> cir) {
        if (CharacterMenu.free(this)) cir.setReturnValue(false);
    }
}
