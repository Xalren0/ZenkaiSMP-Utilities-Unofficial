package fr.zenkaismputilities.item;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Favourite items: the player can no longer throw them, neither with the Drop key (alone or with Ctrl) nor by clicking outside a menu. A
 * favourite always wins over "Auto drop". Death and server commands remain up to the server.
 */
public final class Favorites {
    private Favorites() {}

    public static final ItemList LIST = new ItemList("favorites", false);
    /** Mouse slot outside of any menu. */
    private static final int OUTSIDE = AbstractContainerMenu.SLOT_CLICKED_OUTSIDE;
    private static long told;

    public static boolean has(ItemStack stack) {
        return Settings.get().item.favoriteItems && LIST.find(stack) != null;
    }

    /** True: the item stays, and the player knows why. */
    public static boolean keeps(ItemStack stack) {
        if (!has(stack)) return false;
        long now = System.currentTimeMillis();
        LocalPlayer player = Minecraft.getInstance().player;
        // The held key repeats: a single message per second.
        if (player != null && Math.abs(now - told) > 1000) {
            told = now;
            player.displayClientMessage(Ui.text(L.t("Favorite: this item cannot be dropped")), true);
            Sfx.click();
        }
        return true;
    }

    /** A menu click that would throw a favourite. */
    public static boolean blocks(int slot, ClickType type, AbstractContainerMenu menu) {
        if (type == ClickType.THROW && slot >= 0 && slot < menu.slots.size()) return keeps(menu.getSlot(slot).getItem());
        return slot == OUTSIDE && (type == ClickType.PICKUP || type == ClickType.THROW) && keeps(menu.getCarried());
    }

    /** The key adds or removes the item under the mouse, in any inventory. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (ModKeys.FAVORITE.isUnbound() || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || screen.getFocused() instanceof EditBox) return;
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || slot.getItem().isEmpty() || !ModKeys.FAVORITE.matches(event.getKeyCode(), event.getScanCode())) return;
        toggle(slot.getItem());
        event.setCanceled(true);
    }

    /** In play: the held item. */
    public static void held() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !player.getMainHandItem().isEmpty()) toggle(player.getMainHandItem());
    }

    private static void toggle(ItemStack stack) {
        LIST.toggle(stack);
        Sfx.click();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Ui.text((LIST.find(stack) != null ? L.t("Added to your favorites: %s")
                : L.t("Removed from your favorites: %s")).formatted(stack.getHoverName().getString())), true);
    }

    /** Small star on the player's favourites, in every inventory. */
    @SubscribeEvent
    public static void onDraw(ContainerScreenEvent.Render.Foreground event) {
        if (!Settings.get().item.favoriteItems || LIST.get().isEmpty()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        for (Slot slot : event.getContainerScreen().getMenu().slots) {
            if (player != null && slot.container == player.getInventory() && slot.isActive() && has(slot.getItem()))
                star(event.getGuiGraphics(), slot.x, slot.y);
        }
    }

    private static final String[] STAR = {"..#..", "#####", ".###.", ".#.#."};

    static void star(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        g.fill(x - 1, y - 1, x + 6, y + 5, 0xB0000000);
        Ui.sprite(g, STAR, x, y, 0xFFFFD34D);
        g.pose().popPose();
    }
}
