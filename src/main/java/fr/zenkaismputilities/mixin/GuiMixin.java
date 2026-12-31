package fr.zenkaismputilities.mixin;

import fr.zenkaismputilities.hud.MasteryBar;
import fr.zenkaismputilities.item.HandRefill;
import fr.zenkaismputilities.item.Senzuwarma;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mastery in place of experience. Here and not in an event: the place, size and opacity chosen for the bar stay. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true, require = 0)
    private void zenkaismp$mastery(GuiGraphics g, int x, CallbackInfo ci) {
        if (MasteryBar.draw(g, x)) ci.cancel();
    }

    /** Held slot, in each hand: the inventory total, on display only. */
    @Redirect(method = "renderSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"), require = 0)
    private void zenkaismp$total(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        g.renderItemDecorations(font, stack, x, y, HandRefill.label(stack));
    }

    /** Name of the item just taken in hand. */
    @Redirect(method = "renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"), require = 0)
    private Component zenkaismp$name(ItemStack stack) {
        return Senzuwarma.name(stack, stack.getHoverName());
    }
}
