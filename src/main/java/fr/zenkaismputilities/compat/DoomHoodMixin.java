package fr.zenkaismputilities.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.Skins;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Masque de Doom caché : la capuche seule est dessinée, à la même place (Skins). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.WearableRendering", remap = false)
public abstract class DoomHoodMixin {
    @Redirect(method = "render", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;m_269128_(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V"))
    private static void zenkaismp$hood(ItemRenderer items, ItemStack hat, ItemDisplayContext context, int light, int overlay, PoseStack pose, MultiBufferSource buffers,
                                       Level level, int seed, Player player, String slot, PoseStack outer, MultiBufferSource all, int glow) {
        BakedModel hood = Skins.hood(player, hat);
        if (hood == null) items.renderStatic(hat, context, light, overlay, pose, buffers, level, seed);
        else items.render(hat, context, false, pose, buffers, light, overlay, hood);
    }
}
