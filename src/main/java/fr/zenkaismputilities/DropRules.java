package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Objets jetés tout seuls, choisis par le joueur (config/zenkaismp_utilities-drops.json). Un objet est reconnu comme pour la vente :
 * type, nom, apparence, enchantements et description. Un objet renommé ou enchanté ne part donc pas avec les autres.
 * Le mod ne peut pas détruire un objet : seul le serveur le pourrait, et on ne lui connaît pas de commande pour ça.
 */
final class DropRules {
    private DropRules() {}

    static final ItemList LIST = new ItemList("drops", true);
    private static final DropLogic.Pace PACE = new DropLogic.Pace();
    private static int ticks;

    static List<ItemList.Rule> get() {
        return LIST.get();
    }

    static ItemList.Rule find(ItemStack stack) {
        return LIST.find(stack);
    }

    static void tick(Minecraft mc) {
        if (++ticks % DropLogic.EVERY != 0) return;
        Settings s = Settings.get();
        LocalPlayer player = mc.player;
        if (!s.dropOn || player == null || get().isEmpty()) return;
        // Menu ouvert, vente, cuisson ou voyage : les objets bougent déjà pour une autre raison.
        if (!Popup.room(mc) || player.isSpectator() || player.isDeadOrDying() || player.containerMenu != player.inventoryMenu
                || !player.inventoryMenu.getCarried().isEmpty() || SellEngine.running() || SmeltEngine.running() || BlockEngine.running() || KeyForge.running() || VaultRun.running()
                || !MoneyTrip.idle() || !Busy.settled()) return;
        long now = System.currentTimeMillis();
        if (!PACE.free(now)) return;
        for (int slot = 0; slot < DropLogic.SLOTS; slot++) {
            if (!DropLogic.allowed(slot, player.getInventory().selected, s.dropBar) || find(player.getInventory().items.get(slot)) == null
                    || Favorites.has(player.getInventory().items.get(slot)) || s.vaultOn && VaultRun.LIST.find(player.getInventory().items.get(slot)) != null) continue;
            PACE.add(now);
            // Comme Ctrl + la touche Jeter sur la case.
            mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, DropLogic.menuSlot(slot), 1, ClickType.THROW, player);
            return;
        }
    }
}
