package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.hud.MenuTwin;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Cape of the menu character (MenuTwin). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.capas.ClientCapas", remap = false)
public abstract class TwinCapeMixin {
    @ModifyVariable(method = "de", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private static Player zenkaismp$real(Player player) {
        return MenuTwin.real(player);
    }
}
