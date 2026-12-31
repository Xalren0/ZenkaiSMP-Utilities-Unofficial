package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/** Skins d'arme : le serveur les pose sur l'objet tenu. L'arme est prise dans la barre le temps du changement, puis la main revient. */
final class Weapons {
    private Weapons() {}

    enum Ready { YES, SOON, NO }

    private static int before = -1, moved = -1, takenAt;

    static int model(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt("CustomModelData") : 0;
    }

    /** L'arme dont le joueur voit le skin : en main, sinon la première de sa barre. */
    static ItemStack mine(Player me) {
        ItemStack held = me.getMainHandItem();
        if (Preview.holds(held)) held = ItemStack.EMPTY;
        if (held.getItem() instanceof SwordItem || model(held) != 0) return held;
        Inventory inventory = me.getInventory();
        for (int i = 0; i < Inventory.getSelectionSize(); i++) if (inventory.getItem(i).getItem() instanceof SwordItem) return inventory.getItem(i);
        return ItemStack.EMPTY;
    }

    /** Vrai si cet objet peut porter ce modèle : le pack du serveur le dit. */
    private static boolean accepts(Player me, ItemStack stack, int model) {
        if (stack.isEmpty() || model == 0) return false;
        if (model(stack) == model) return true;
        ItemStack plain = new ItemStack(stack.getItem()), dressed = plain.copy();
        dressed.getOrCreateTag().putInt("CustomModelData", model);
        var items = Minecraft.getInstance().getItemRenderer();
        return items.getModel(dressed, me.level(), me, 0) != items.getModel(plain, me.level(), me, 0);
    }

    /** Une arme qui accepte ce modèle est en main, et le serveur le sait. SOON : elle vient d'y être prise. */
    static Ready ready(Minecraft mc, int model) {
        LocalPlayer me = mc.player;
        Inventory inventory = me.getInventory();
        if (accepts(me, inventory.getSelected(), model)) return moved == inventory.selected && me.tickCount - takenAt < 2 ? Ready.SOON : Ready.YES;
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (!accepts(me, inventory.getItem(i), model)) continue;
            if (before < 0) before = inventory.selected;
            inventory.selected = moved = i;
            takenAt = me.tickCount;
            return Ready.SOON;
        }
        return Ready.NO;
    }

    /** Rend la main d'avant, sauf si le joueur en a choisi une autre entre-temps. */
    static void back() {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && before >= 0 && me.getInventory().selected == moved) me.getInventory().selected = before;
        forget();
    }

    static void forget() {
        before = moved = -1;
    }
}
