package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.MenuTwin;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Accessoires du personnage des menus (MenuTwin). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ClientWearables", remap = false)
public abstract class TwinWearMixin {
    @ModifyVariable(method = "id", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private static Player zenkaismp$real(Player player) {
        return MenuTwin.real(player);
    }
}
