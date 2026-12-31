package fr.zenkaismputilities.compat.glow;

import fr.zenkaismputilities.render.GlowMask;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Capes of DragonMineZ armour: GeckoLib draws them without going through the glowing outline, which therefore shone through. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.GeoArmorRenderer", remap = false)
public abstract class GlowCapeMixin {
    @ModifyVariable(method = "m_7695_", at = @At("STORE"), ordinal = 0, require = 0, remap = false)
    private MultiBufferSource zenkaismp$outlined(MultiBufferSource source) {
        return GlowMask.worn(source);
    }
}
