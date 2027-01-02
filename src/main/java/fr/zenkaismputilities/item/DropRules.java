package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForge;
import fr.zenkaismputilities.craft.SmeltEngine;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.travel.MoneyTrip;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

/**
 * Items thrown away automatically, chosen by the player (config/zenkaismp_utilities-drops.json). An item is recognised as for selling:
 * type, name, appearance, enchantments and description. A renamed or enchanted item therefore does not go with the others. The mod cannot
 * destroy an item: only the server could, and no command is known for that.
 */
public final class DropRules {
    private DropRules() {}

    public static final ItemList LIST = new ItemList("drops", true);
    private static final DropLogic.Pace PACE = new DropLogic.Pace();
    private static int ticks;

    static List<ItemList.Rule> get() {
        return LIST.get();
    }

    static ItemList.Rule find(ItemStack stack) {
        return LIST.find(stack);
    }

    public static void tick(Minecraft mc) {
        if (++ticks % DropLogic.EVERY != 0) return;
        Settings s = Settings.get();
        LocalPlayer player = mc.player;
        if (!s.item.dropOn || player == null || get().isEmpty()) return;
        // Open menu, sale, smelting or travel: items are already moving for another reason.
        if (!Popup.room(mc) || player.isSpectator() || player.isDeadOrDying() || player.containerMenu != player.inventoryMenu
                || !player.inventoryMenu.getCarried().isEmpty() || SellEngine.running() || SmeltEngine.running() || BlockEngine.running()
                || KeyForge.running() || VaultRun.running()
                || !MoneyTrip.idle() || !Busy.settled()) return;
        long now = System.currentTimeMillis();
        if (!PACE.free(now)) return;
        for (int slot = 0; slot < DropLogic.SLOTS; slot++) {
            if (!DropLogic.allowed(slot, player.getInventory().selected, s.item.dropBar)
                    || find(player.getInventory().items.get(slot)) == null
                    || Favorites.has(player.getInventory().items.get(slot)) || s.item.vaultOn
                    && VaultRun.LIST.find(player.getInventory().items.get(slot)) != null) continue;
            PACE.add(now);
            // Like Ctrl + the Drop key on the slot.
            mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, DropLogic.menuSlot(slot), 1, ClickType.THROW, player);
            return;
        }
    }
}
