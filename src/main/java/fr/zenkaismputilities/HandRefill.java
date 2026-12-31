package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Item tenu, dans chaque main : la case montre le total de l'inventaire, et un stack fini est remplacé par un autre du même objet.
 * Le remplacement est un clic d'inventaire normal (échange avec la touche 1-9, ou F pour la main secondaire).
 */
public final class HandRefill {
    private HandRefill() {}

    private static final int NEVER = -1000;
    private static final int[] COUNTS = new int[Inventory.INVENTORY_SIZE];
    private static final Hand MAIN = new Hand(InteractionHand.MAIN_HAND), OFF = new Hand(InteractionHand.OFF_HAND);
    private static final Hand[] HANDS = {MAIN, OFF};
    private static LocalPlayer owner;
    private static int now;

    static void tick(Minecraft mc) {
        now++;
        LocalPlayer player = mc.player;
        // Un nouveau joueur : autre lobby ou retour à la vie, l'inventaire n'est plus le même.
        boolean ready = player != null && player == owner && Settings.get().handRefill;
        owner = player;
        // Écran ouvert ou objets déplacés par nos automatismes : ce qui change dans la main ne vient pas du joueur.
        boolean busy = !ready || !Popup.room(mc) || SellEngine.running() || SmeltEngine.running() || BlockEngine.running() || KeyForge.running() || VaultRun.running()
                || player.isSpectator() || player.isDeadOrDying();
        for (Hand hand : HANDS) {
            hand.total = ready && Settings.get().handTotal ? hand.sum(player) : 0;
            if (busy) hand.forget();
            else hand.tick(mc, player);
        }
    }

    /** Clic droit pris en compte par le jeu, même très court. */
    @SubscribeEvent(receiveCanceled = true)
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || owner == null) return;
        Hand hand = event.getHand() == InteractionHand.OFF_HAND ? OFF : MAIN;
        if (!owner.getItemInHand(hand.side).isEmpty()) hand.usedAt = now;
    }

    /** Le joueur jette lui-même ce qu'il tient : toujours la main principale. */
    public static void dropped() {
        MAIN.forget();
    }

    /** Texte d'une case tenue, ou null pour laisser celui du jeu. */
    public static String label(ItemStack stack) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player != owner) return null;
        return stack == player.getMainHandItem() ? MAIN.label(player, stack) : stack == player.getOffhandItem() ? OFF.label(player, stack) : null;
    }

    /** Remplit COUNTS. Nom et données comptent : deux objets du serveur qui partagent le même type restent séparés. */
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
        /** Un exemplaire de l'objet tenu, gardé après la fin du stack. */
        private ItemStack kept = ItemStack.EMPTY;
        private int slot = -1, usedAt = NEVER, filledAt = NEVER;
        /** Total affiché, recalculé à chaque tick et jamais à chaque image. */
        private int total;
        private String label = "";

        private Hand(InteractionHand side) {
            this.side = side;
        }

        /** Case de l'inventaire tenue par cette main. */
        private int slot(LocalPlayer player) {
            return side == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : player.getInventory().selected;
        }

        private int sum(LocalPlayer player) {
            ItemStack held = player.getItemInHand(side);
            if (held.isEmpty() || held.isDamageableItem()) return 0;
            // La main secondaire n'est pas dans les 36 cases comptées.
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
            // Un outil cassé n'est pas remplacé, et un objet passé dans l'autre main n'est pas fini.
            InteractionHand other = side == InteractionHand.OFF_HAND ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (now - usedAt > RefillLogic.USED || kept.isDamageableItem() || ItemStack.isSameItemSameTags(kept, player.getItemInHand(other))) {
                forget();
                return;
            }
            if (!RefillLogic.finished(now, usedAt, filledAt) || player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()) return;
            count(inventory, kept);
            int from = RefillLogic.source(COUNTS, inventory.selected);
            if (from < 0) {
                forget();
                return;
            }
            filledAt = now;
            // Dans ce menu, la barre 1-9 est rangée à partir de 36 ; les autres cases gardent leur numéro.
            mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, from < 9 ? 36 + from : from, slot, ClickType.SWAP, player);
            if (Settings.get().handTotal) total = sum(player);
        }

        private void forget() {
            kept = ItemStack.EMPTY;
            usedAt = NEVER;
            slot = -1;
        }

        private String label(LocalPlayer player, ItemStack stack) {
            // La case vient de changer : l'ancien total ne va pas avec ce nouvel objet.
            if (total <= stack.getCount() || slot >= 0 && slot != slot(player)) return null;
            String text = Integer.toString(total);
            return label = text.equals(label) ? label : text;
        }
    }
}
