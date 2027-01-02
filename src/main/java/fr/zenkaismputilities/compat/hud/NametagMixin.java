package fr.zenkaismputilities.compat.hud;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.hud.NameTags;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ZenkaiExtra lines above players: rank, clan, name and title are hidden separately (NameTags). */
@Pseudo
@Mixin(targets = "com.nonopichy.yggdrasilremake.client.nametags.NametagRenderer", remap = false)
public abstract class NametagMixin {
    @Inject(method = "render", at = @At("HEAD"), require = 0, remap = false)
    private static void zenkaismp$start(Entity entity, PoseStack pose, MultiBufferSource buffers, int light,
            CallbackInfoReturnable<Boolean> cir) {
        NameTags.start(entity);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/nonopichy/yggdrasilremake/client/nametags/AnimatedGlyph;animar(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/Component;"),
            require = 0, remap = false)
    private static Component zenkaismp$cut(Component line) {
        return NameTags.cut(line);
    }

    /** An empty line would keep its small black background. */
    @Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 0, remap = true,
            target = "Lnet/minecraft/client/gui/Font;drawInBatch(Lnet/minecraft/network/chat/Component;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I"),
            require = 0, remap = false)
    private static int zenkaismp$row(Font font, Component line, float x, float y, int color, boolean shadow,
            Matrix4f matrix, MultiBufferSource buffers,
                                     Font.DisplayMode mode, int back, int light) {
        return NameTags.nothing(line) ? 0 : font.drawInBatch(line, x, y, color, shadow, matrix, buffers, mode, back, light);
    }

    /** Rank drawn with an item. */
    @Redirect(method = "render", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V"),
            require = 0, remap = false)
    private static void zenkaismp$icon(ItemRenderer items, ItemStack icon, ItemDisplayContext context, int light, int overlay,
            PoseStack pose, MultiBufferSource buffers,
                                       Level level, int seed) {
        if (!NameTags.hidesTag()) items.renderStatic(icon, context, light, overlay, pose, buffers, level, seed);
    }

    @Inject(method = "titulo", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void zenkaismp$title(CallbackInfo ci) {
        if (NameTags.hidesTitle()) ci.cancel();
    }
}
