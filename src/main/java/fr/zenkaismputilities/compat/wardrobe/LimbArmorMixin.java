package fr.zenkaismputilities.compat.wardrobe;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.wardrobe.Limbs;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Armour of a half-hidden limb: cut at the same place (Limbs). */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.layer.ItemArmorGeoLayer", remap = false)
public abstract class LimbArmorMixin {
    @ModifyVariable(method = "renderVanillaArmorPiece", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private ModelPart zenkaismp$shorter(ModelPart part, PoseStack pose, LivingEntity wearer, @Coerce Object bone, EquipmentSlot slot,
            ItemStack stack,
            ModelPart same, MultiBufferSource buffers,
                                        float partial, int light, int overlay) {
        return Limbs.armor(part, bone);
    }
}
