package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForge;
import fr.zenkaismputilities.craft.SmeltEngine;
import fr.zenkaismputilities.market.SellEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Held item, in each hand: the slot shows the inventory total, and a finished stack is replaced by another of the same item. The
 * replacement is a normal inventory click (swap with the 1-9 key, or F for the off hand).
 */
public final class HandRefill {
    private HandRefill() {}

    private static final int NEVER = -1000;
    private static final int[] COUNTS = new int[Inventory.INVENTORY_SIZE];
    private static final Hand MAIN = new Hand(InteractionHand.MAIN_HAND), OFF = new Hand(InteractionHand.OFF_HAND);
    private static final Hand[] HANDS = {MAIN, OFF};
    private static LocalPlayer owner;
    private static int now;

    public static void tick(Minecraft mc) {
        now++;
        LocalPlayer player = mc.player;
        // A new player: another lobby or a respawn, the inventory is no longer the same.
        boolean ready = player != null && player == owner && Settings.get().item.handRefill;
        owner = player;
        // Open screen or items moved by our automatic actions: what changes in hand does not come from the player.
        boolean busy = !ready || !Popup.room(mc) || SellEngine.running() || SmeltEngine.running() || BlockEngine.running()
                || KeyForge.running() || VaultRun.running()
                || player.isSpectator() || player.isDeadOrDying();
        for (Hand hand : HANDS) {
            hand.total = ready && Settings.get().item.handTotal ? hand.sum(player) : 0;
            if (busy) hand.forget();
            else hand.tick(mc, player);
        }
    }

    /** Right click taken into account by the game, even a very short one. */
    @SubscribeEvent(receiveCanceled = true)
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || owner == null) return;
        Hand hand = event.getHand() == InteractionHand.OFF_HAND ? OFF : MAIN;
        if (!owner.getItemInHand(hand.side).isEmpty()) hand.usedAt = now;
    }

    /** The player throws what they hold themselves: always the main hand. */
    public static void dropped() {
        MAIN.forget();
    }

    /** Text of a held slot, or null to leave the game's. */
    public static String label(ItemStack stack) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player != owner) return null;
        return stack == player.getMainHandItem() ? MAIN.label(player, stack) : stack == player.getOffhandItem()
                ? OFF.label(player, stack) : null;
    }

    /** Fills COUNTS. Name and data count: two server items sharing the same type stay separate. */
    private static int count(Inventory inventory, ItemStack wanted) {
        int sum = 0;
        for (int i = 0; i < COUNTS.length; i++) {
            ItemStack stack = inventory.items.get(i);
            COUNTS[i] = !stack.isEmpty() && ItemStack.isSameItemSameTags(stack, wanted) ? stack.getCount() : 0;
            sum += COUNTS[i];
        }
        return sum;
    }

    private static final class Hand {
        private final InteractionHand side;
        /** A copy of the held item, kept after the end of the stack. */
        private ItemStack kept = ItemStack.EMPTY;
        private int slot = -1, usedAt = NEVER, filledAt = NEVER;
        /** Displayed total, recomputed on every tick and never on every frame. */
        private int total;
        private String label = "";

        private Hand(InteractionHand side) {
            this.side = side;
        }

        /** Inventory slot held by this hand. */
        private int slot(LocalPlayer player) {
            return side == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : player.getInventory().selected;
        }

        private int sum(LocalPlayer player) {
            ItemStack held = player.getItemInHand(side);
            if (held.isEmpty() || held.isDamageableItem()) return 0;
            // The off hand is not among the 36 counted slots.
            return count(player.getInventory(), held) + (side == InteractionHand.OFF_HAND ? held.getCount() : 0);
        }

        private void tick(Minecraft mc, LocalPlayer player) {
            Inventory inventory = player.getInventory();
            ItemStack held = player.getItemInHand(side);
            if (slot != slot(player)) forget();
            slot = slot(player);
            if (!held.isEmpty()) {
                if (!ItemStack.isSameItemSameTags(kept, held)) {
                    kept = held.copyWithCount(1);
                    usedAt = NEVER;
                }
                if (player.isUsingItem() && player.getUsedItemHand() == side) usedAt = now;
                return;
            }
            if (kept.isEmpty()) return;
            // A broken tool is not replaced, and an item moved to the other hand is not finished.
            InteractionHand other = side == InteractionHand.OFF_HAND ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (now - usedAt > RefillLogic.USED || kept.isDamageableItem()
                    || ItemStack.isSameItemSameTags(kept, player.getItemInHand(other))) {
                forget();
                return;
            }
            if (!RefillLogic.finished(now, usedAt, filledAt) || player.containerMenu != player.inventoryMenu
                    || !player.inventoryMenu.getCarried().isEmpty()) return;
            count(inventory, kept);
            int from = RefillLogic.source(COUNTS, inventory.selected);
            if (from < 0) {
                forget();
                return;
            }
            filledAt = now;
            // In this menu, the hotbar is stored from 36 on; the other slots keep their number.
            mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId,
                    from < 9 ? 36 + from : from, slot, ClickType.SWAP, player);
            if (Settings.get().item.handTotal) total = sum(player);
        }

        private void forget() {
            kept = ItemStack.EMPTY;
            usedAt = NEVER;
            slot = -1;
        }

        private String label(LocalPlayer player, ItemStack stack) {
            // The slot has just changed: the former total does not go with this new item.
            if (total <= stack.getCount() || slot >= 0 && slot != slot(player)) return null;
            String text = Integer.toString(total);
            return label = text.equals(label) ? label : text;
        }
    }
}
