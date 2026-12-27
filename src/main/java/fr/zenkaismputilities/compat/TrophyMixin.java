package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.Trophies;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Trophée gagné, annoncé par ZenkaiExtra : son thème se débloque sans attendre l'ouverture de /trophies. */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.social.AvisoTrofeu", remap = false)
public abstract class TrophyMixin {
    @Inject(method = "receber", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$earned(CompoundTag tag, CallbackInfo ci) {
        Trophies.toast(tag);
    }
}
