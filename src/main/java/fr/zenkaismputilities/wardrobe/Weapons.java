package fr.zenkaismputilities.wardrobe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/**
 * Weapon skins: the server puts them on the held item. The weapon is taken in the hotbar for the time of the change, then the hand comes
 * back.
 */
final class Weapons {
    private Weapons() {}

    enum Ready { YES, SOON, NO }

    private static int before = -1, moved = -1, takenAt;

    static int model(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt("CustomModelData") : 0;
    }

    /** The weapon whose skin the player sees: in hand, otherwise the first one of the hotbar. */
    static ItemStack mine(Player me) {
        ItemStack held = me.getMainHandItem();
        if (Preview.holds(held)) held = ItemStack.EMPTY;
        if (held.getItem() instanceof SwordItem || model(held) != 0) return held;
        Inventory inventory = me.getInventory();
        for (int i = 0; i < Inventory.getSelectionSize(); i++) if (inventory.getItem(i).getItem() instanceof SwordItem)
            return inventory.getItem(i);
        return ItemStack.EMPTY;
    }

    /** True when this item can wear this model: the server pack says so. */
    private static boolean accepts(Player me, ItemStack stack, int model) {
        if (stack.isEmpty() || model == 0) return false;
        if (model(stack) == model) return true;
        ItemStack plain = new ItemStack(stack.getItem()), dressed = plain.copy();
        dressed.getOrCreateTag().putInt("CustomModelData", model);
        var items = Minecraft.getInstance().getItemRenderer();
        return items.getModel(dressed, me.level(), me, 0) != items.getModel(plain, me.level(), me, 0);
    }

    /** A weapon that accepts this model is in hand, and the server knows it. SOON: it has just been taken there. */
    static Ready ready(Minecraft mc, int model) {
        LocalPlayer me = mc.player;
        Inventory inventory = me.getInventory();
        if (accepts(me, inventory.getSelected(), model)) return moved == inventory.selected && me.tickCount - takenAt < 2 ? Ready.SOON
                : Ready.YES;
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (!accepts(me, inventory.getItem(i), model)) continue;
            if (before < 0) before = inventory.selected;
            inventory.selected = moved = i;
            takenAt = me.tickCount;
            return Ready.SOON;
        }
        return Ready.NO;
    }

    /** Gives the previous hand back, unless the player chose another one meanwhile. */
    static void back() {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && before >= 0 && me.getInventory().selected == moved) me.getInventory().selected = before;
        forget();
    }

    static void forget() {
        before = moved = -1;
    }
}
