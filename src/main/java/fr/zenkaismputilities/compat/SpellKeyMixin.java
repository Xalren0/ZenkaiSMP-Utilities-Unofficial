package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.SpellWheel;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Roue des techniques : DragonMineZ croit la touche de l'emplacement choisi tenue, et fait le reste lui-même. */
@Pseudo
@Mixin(targets = "com.dragonminez.client.util.KeyBinds", remap = false)
public abstract class SpellKeyMixin {
    @Inject(method = "isChordDown", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$wheel(KeyMapping mapping, CallbackInfoReturnable<Boolean> cir) {
        if (SpellWheel.presses(mapping)) cir.setReturnValue(true);
        else if (SpellWheel.mutes(mapping)) cir.setReturnValue(false);
    }

    @Inject(method = "isBarModifierActive", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$bars(KeyModifier modifier, CallbackInfoReturnable<Boolean> cir) {
        if (SpellWheel.ignoresBars()) cir.setReturnValue(false);
    }
}
