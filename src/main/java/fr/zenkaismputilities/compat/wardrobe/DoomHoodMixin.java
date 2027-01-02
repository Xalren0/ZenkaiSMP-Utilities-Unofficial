package fr.zenkaismputilities.compat.wardrobe;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.wardrobe.Capes;
import fr.zenkaismputilities.wardrobe.Horns;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Head accessory drawn along with a Doom cape. Doom mask hidden, hood lowered: what is left is drawn in the same place, and the
 * hair comes back (Capes). Darkness Crown: its horns alone (Horns).
 */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.WearableRendering", remap = false)
public abstract class DoomHoodMixin {
    @Unique private static Player zenkaismp$asked;

    @Redirect(method = "render", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;m_269128_(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V"))
    private static void zenkaismp$hood(ItemRenderer items, ItemStack hat, ItemDisplayContext context, int light, int overlay,
            PoseStack pose, MultiBufferSource buffers,
                                       Level level, int seed, Player player, String slot, PoseStack outer, MultiBufferSource all,
                                       int glow) {
        if (Capes.bare(player, hat)) return;
        BakedModel doom = Capes.head(player, hat), head = doom == null ? Horns.head(player, hat) : doom;
        if (head == null) items.renderStatic(hat, context, light, overlay, pose, buffers, level, seed);
        else items.render(hat, context, false, pose, buffers, light, overlay, head);
    }

    /** The accessory first, then the hood or the mask as usual. */
    @Shadow(remap = false)
    public static void render(Player player, String slot, PoseStack pose, MultiBufferSource buffers, int light) {}

    @Inject(method = "render", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$hat(Player player, String slot, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (PresetLogic.HEAD.equals(slot)) Capes.again(() -> render(player, slot, pose, buffers, light));
    }

    @Inject(method = "hidesHair", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$ask(Player player, CallbackInfoReturnable<Boolean> cir) {
        zenkaismp$asked = player;
    }

    @ModifyArg(method = "hidesHair", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/nonopichy/yggdrasilremake/common/zenkai/cosmetics/WardrobeCatalog;find(Ljava/lang/String;)Lcom/nonopichy/yggdrasilremake/common/zenkai/cosmetics/WardrobeCatalog$Entry;"))
    private static String zenkaismp$covering(String hat) {
        return Capes.covering(zenkaismp$asked, hat);
    }
}
