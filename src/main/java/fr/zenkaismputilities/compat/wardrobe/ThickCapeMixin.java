package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Capes;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cape of an armour: its two sides share one place and flicker, red and blue on King Vegeta (Capes.THICK). */
@Pseudo
@Mixin(targets = "com.dragonminez.common.init.armor.client.model.ArmorCapeModel", remap = false)
public abstract class ThickCapeMixin {
    @Inject(method = "getModelResource(Lcom/dragonminez/common/init/armor/DbzArmorCapeItem;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void zenkaismp$thick(CallbackInfoReturnable<ResourceLocation> cir) {
        cir.setReturnValue(Capes.THICK);
    }
}
