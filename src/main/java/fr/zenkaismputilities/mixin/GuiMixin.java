package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.HandRefill;
import fr.zenkaismputilities.MasteryBar;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mastery à la place de l'expérience. Ici et non dans un événement : la place, la taille et l'opacité choisies pour la barre restent. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$mastery(GuiGraphics g, int x, CallbackInfo ci) {
        if (MasteryBar.draw(g, x)) ci.cancel();
    }

    /** Case tenue, dans chaque main : le total de l'inventaire, à l'affichage seulement. */
    @Redirect(method = "renderSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"), require = 0)
    private void zenkaismp$total(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        g.renderItemDecorations(font, stack, x, y, HandRefill.label(stack));
    }
}
