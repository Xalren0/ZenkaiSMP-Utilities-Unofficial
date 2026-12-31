package fr.zenkaismputilities.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.hud.HudEraser;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** require = 0: if a signature differs, the game still starts. */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
    @Shadow
    public abstract PoseStack pose();

    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$blit(ResourceLocation texture, int x1, int x2, int y1, int y2, int z,
                                float u0, float u1, float v0, float v1, CallbackInfo ci) {
        if (HudEraser.erases(pose().last().pose(), x1, y1, x2, y2)) ci.cancel();
    }

    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFFFFFF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$blitColor(ResourceLocation texture, int x1, int x2, int y1, int y2, int z,
                                     float r, float g, float b, float a,
                                     float u0, float u1, float v0, float v1, CallbackInfo ci) {
        if (HudEraser.erases(pose().last().pose(), x1, y1, x2, y2)) ci.cancel();
    }

    @Inject(method = "fill(Lnet/minecraft/client/renderer/RenderType;IIIIII)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$fill(RenderType type, int x1, int y1, int x2, int y2, int z, int color,
                                CallbackInfo ci) {
        if (HudEraser.erases(pose().last().pose(), x1, y1, x2, y2)) ci.cancel();
    }

    @Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$text(Font font, String text, int x, int y, int color, boolean shadow,
                                CallbackInfoReturnable<Integer> cir) {
        if (text != null && HudEraser.starts(pose().last().pose(), x, y)
                && HudEraser.erases(pose().last().pose(), x, y, x + font.width(text), y + 8)) {
            cir.setReturnValue(x);
        }
    }

    @Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$glyphs(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow,
                                  CallbackInfoReturnable<Integer> cir) {
        if (HudEraser.starts(pose().last().pose(), x, y) && HudEraser.erases(pose().last().pose(), x, y, x + font.width(text), y + 8)) {
            cir.setReturnValue(x);
        }
    }

    @Inject(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$item(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int z,
                                CallbackInfo ci) {
        if (HudEraser.erases(pose().last().pose(), x, y, x + 16, y + 16)) ci.cancel();
    }
}
