package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.GlowMask;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Capes des armures de DragonMineZ : GeckoLib les dessine sans passer par le contour lumineux, qui brillait donc à travers. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.GeoArmorRenderer", remap = false)
public abstract class GlowCapeMixin {
    @ModifyVariable(method = "m_7695_", at = @At("STORE"), ordinal = 0, require = 0, remap = false)
    private MultiBufferSource zenkaismp$outlined(MultiBufferSource source) {
        return GlowMask.worn(source);
    }
}
