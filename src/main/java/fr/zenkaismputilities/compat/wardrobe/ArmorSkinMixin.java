package fr.zenkaismputilities.compat.wardrobe;

import fr.zenkaismputilities.wardrobe.Skins;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Texture of our outfits, and server armour in HD (Skins). */
@Pseudo
@Mixin(targets = "com.dragonminez.client.util.ArmorTextureResolver", remap = false)
public abstract class ArmorSkinMixin {
    @Inject(method = "resolve", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$skin(String mod, String item, EquipmentSlot slot, ItemStack stack,
            CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation ours = Skins.texture(item, slot, stack);
        if (ours != null) cir.setReturnValue(ours);
    }

    @Inject(method = "resolve", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$sharper(String mod, String item, EquipmentSlot slot, ItemStack stack,
            CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation ours = Skins.sharper(cir.getReturnValue(), slot);
        if (ours != null) cir.setReturnValue(ours);
    }
}
