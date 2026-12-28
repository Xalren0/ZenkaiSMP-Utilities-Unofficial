package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
 * Objets favoris : le joueur ne peut plus les jeter, ni avec la touche Jeter (seule ou avec Ctrl), ni en cliquant hors
 * d'un menu. Un favori l'emporte toujours sur « Jeter tout seul ». La mort et les commandes du serveur restent au serveur.
 */
public final class Favorites {
    private Favorites() {}

    static final ItemList LIST = new ItemList("favorites", false);
    /** Case de la souris hors de tout menu. */
    private static final int OUTSIDE = AbstractContainerMenu.SLOT_CLICKED_OUTSIDE;
    private static long told;

    static boolean has(ItemStack stack) {
        return Settings.get().favoriteItems && LIST.find(stack) != null;
    }

    /** Vrai : l'objet reste, et le joueur sait pourquoi. */
    public static boolean keeps(ItemStack stack) {
        if (!has(stack)) return false;
        long now = System.currentTimeMillis();
        LocalPlayer player = Minecraft.getInstance().player;
        // La touche tenue se répète : un seul message par seconde.
        if (player != null && Math.abs(now - told) > 1000) {
            told = now;
            player.displayClientMessage(Ui.text(L.t("Favorite: this item cannot be dropped", "Favori : cet objet ne peut pas être jeté")), true);
            Sfx.click();
        }
        return true;
    }

    /** Un clic de menu qui jetterait un favori. */
    public static boolean blocks(int slot, ClickType type, AbstractContainerMenu menu) {
        if (type == ClickType.THROW && slot >= 0 && slot < menu.slots.size()) return keeps(menu.getSlot(slot).getItem());
        return slot == OUTSIDE && (type == ClickType.PICKUP || type == ClickType.THROW) && keeps(menu.getCarried());
    }

    /** La touche ajoute ou enlève l'objet sous la souris, dans n'importe quel inventaire. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (ClientEvents.FAVORITE.isUnbound() || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox) return;
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || slot.getItem().isEmpty() || !ClientEvents.FAVORITE.matches(event.getKeyCode(), event.getScanCode())) return;
        toggle(slot.getItem());
        event.setCanceled(true);
    }

    /** Dans le jeu : l'objet tenu. */
    static void held() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !player.getMainHandItem().isEmpty()) toggle(player.getMainHandItem());
    }

    private static void toggle(ItemStack stack) {
        LIST.toggle(stack);
        Sfx.click();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Ui.text((LIST.find(stack) != null ? L.t("Added to your favorites: %s", "Ajouté à tes favoris : %s")
                : L.t("Removed from your favorites: %s", "Enlevé de tes favoris : %s")).formatted(stack.getHoverName().getString())), true);
    }

    /** Petite étoile sur les favoris du joueur, dans tous les inventaires. */
    @SubscribeEvent
    public static void onDraw(ContainerScreenEvent.Render.Foreground event) {
        if (!Settings.get().favoriteItems || LIST.get().isEmpty()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        for (Slot slot : event.getContainerScreen().getMenu().slots) {
            if (player != null && slot.container == player.getInventory() && slot.isActive() && has(slot.getItem())) star(event.getGuiGraphics(), slot.x, slot.y);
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
