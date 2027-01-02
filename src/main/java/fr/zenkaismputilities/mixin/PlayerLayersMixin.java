package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.wardrobe.Layers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The jacket and sleeves of a skin do not blink while the mod says something (Layers). */
@Mixin(Player.class)
public abstract class PlayerLayersMixin {
    @Inject(method = "isModelPartShown", at = @At("RETURN"), cancellable = true, require = 0)
    private void zenkaismp$layer(PlayerModelPart part, CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (!self.level().isClientSide) return;
        boolean usual = cir.getReturnValue(), shown = Layers.shown(self, part, usual);
        if (shown != usual) cir.setReturnValue(shown);
    }
}
