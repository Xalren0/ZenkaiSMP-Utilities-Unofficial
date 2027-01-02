package fr.zenkaismputilities.craft;

import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Smelts the chosen items, one stack at a time: take it in hand, check, send /smelt, wait for the server to change the item, then put
 * each slot back. Same precautions as SellEngine, without touching it.
 */
public final class SmeltEngine {
    private SmeltEngine() {}

    private static final int STORAGE = 36, TIMEOUT = 100, RETRIES = 3;
    /** The server kicks beyond 200, and a sale right before may have used 160 of them. */
    private static final int SPAM_LIMIT = 40;

    /** Smeltable item of the inventory. */
    public static class Entry {
        final ItemStack stack, result;
        /** stored: what could be done when counting the chosen chests (ChestBook), 0 without a chest. */
        public int have, chosen, stored;

        protected Entry(ItemStack stack, ItemStack result) {
            this.stack = stack;
            this.result = result;
        }

        /** A customised item never goes with "smelt all": it must be chosen. */
        boolean plain() {
            return !stack.hasTag();
        }
    }

    private static final class Job {
        final Entry entry;
        int left;

        Job(Entry entry, int left) {
            this.entry = entry;
            this.left = left;
        }
    }

    private enum State { NEXT, SEND, CONFIRM }

    private static List<Entry> entries = new ArrayList<>();
    private static final Map<Item, ItemStack> RESULTS = new HashMap<>();
    private static final Deque<Job> queue = new ArrayDeque<>();
    private static State state = State.NEXT;
    private static boolean running;
    private static LocalPlayer owner;
    private static Job current;
    private static int slot, previous, swappedWith, amount, ticks, pause, retries, done, planned, spam;
    private static String status = "", answer = "";

    public static boolean running() {
        return running;
    }

    static String status() {
        return status;
    }

    static List<Entry> entries() {
        return entries;
    }

    /** Recipes come from the server: to be read again each time the menu opens. */
    static void forgetRecipes() {
        RESULTS.clear();
    }

    private static ItemStack result(ItemStack stack) {
        // Tools and armour: never offered, smelting reduces them to nuggets.
        if (stack.isDamageableItem() || stack.getMaxStackSize() == 1) return ItemStack.EMPTY;
        return RESULTS.computeIfAbsent(stack.getItem(), item -> {
            var level = Minecraft.getInstance().level;
            return level == null ? ItemStack.EMPTY : level.getRecipeManager()
                    .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(stack.copy()), level)
                    .map(recipe -> recipe.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
        });
    }

    /** Reads the inventory again, keeping the chosen quantities. */
    static void refresh() {
        List<Entry> fresh = new ArrayList<>();
        LocalPlayer player = Minecraft.getInstance().player;
        for (int i = 0; player != null && i < STORAGE; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty() || result(stack).isEmpty()) continue;
            Entry entry = find(fresh, stack);
            if (entry == null) {
                entry = find(entries, stack);
                if (entry == null) entry = new Entry(stack.copyWithCount(1), result(stack));
                entry.have = 0;
                fresh.add(entry);
            }
            entry.have += stack.getCount();
        }
        if (!running) for (Entry entry : fresh) entry.chosen = Math.min(entry.chosen, entry.have);
        entries = fresh;
    }

    private static Entry find(List<Entry> list, ItemStack stack) {
        for (Entry entry : list) if (ItemStack.isSameItemSameTags(entry.stack, stack)) return entry;
        return null;
    }

    /** Number of items that would be smelted. */
    static int total(boolean all) {
        int total = 0;
        for (Entry entry : entries) total += all ? entry.plain() ? entry.have : 0 : entry.chosen;
        return total;
    }

    static void start(boolean all) {
        LocalPlayer player = Minecraft.getInstance().player;
        refresh();
        if (running || VaultRun.running() || BlockEngine.running() || player == null || total(all) == 0) return;
        queue.clear();
        planned = total(all);
        for (Entry entry : entries) {
            if (all) entry.chosen = entry.plain() ? entry.have : 0;
            if (entry.chosen > 0) queue.add(new Job(entry, entry.chosen));
        }
        owner = player;
        running = true;
        state = State.NEXT;
        done = pause = 0;
        status = progress();
    }

    private static String progress() {
        return L.t("Smelted %s/%s").formatted(done, planned);
    }

    public static void stop(String why) {
        if (!running) return;
        running = false;
        queue.clear();
        if (state != State.NEXT) restore();
        state = State.NEXT;
        status = why + " (" + progress() + ")";
        owner.displayClientMessage(Ui.text("[Zenkai] " + status), false);
    }

    /** Puts back the item set aside and the slot held by the player. */
    private static void restore() {
        if (Minecraft.getInstance().player != owner) return;
        if (swappedWith >= 0 && owner.containerMenu == owner.inventoryMenu && owner.containerMenu.getCarried().isEmpty()) {
            click(swappedWith, slot, ClickType.SWAP);
        }
        swappedWith = -1;
        if (owner.getInventory().selected == slot) select(previous);
    }

    private static void select(int index) {
        if (owner.getInventory().selected == index) return;
        owner.getInventory().selected = index;
        owner.connection.send(new ServerboundSetCarriedItemPacket(index));
    }

    private static void click(int index, int button, ClickType type) {
        // Inventory slot to menu slot: the hotbar comes after the 27 slots.
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(owner.inventoryMenu.containerId,
                index >= 9 ? index : 36 + index, button, type, owner);
    }

    public static void tick() {
        if (spam > 0) spam--;
        Minecraft mc = Minecraft.getInstance();
        if (!running) {
            // The body of another lobby would keep its whole world in memory.
            if (mc.player != owner) owner = null;
            return;
        }
        if (mc.player != owner || mc.level == null) {
            running = false;
            queue.clear();
            state = State.NEXT;
            status = L.t("Stopped: disconnected");
            return;
        }
        if (!(mc.screen instanceof SmeltScreen)) {
            stop(L.t("Stopped: menu closed"));
            return;
        }
        if (owner.isDeadOrDying() || owner.isSpectator() || owner.containerMenu != owner.inventoryMenu
                || !owner.containerMenu.getCarried().isEmpty()) {
            stop(L.t("Stopped: inventory unavailable"));
            return;
        }
        if (state == State.NEXT) prepare();
        else if (state == State.SEND) send();
        else confirm();
    }

    private static boolean matches(ItemStack stack) {
        return !stack.isEmpty() && ItemStack.isSameItemSameTags(stack, current.entry.stack);
    }

    /** Takes in hand a stack to smelt entirely; when it is too large, the wanted quantity is set apart. */
    private static void prepare() {
        current = queue.peek();
        if (current == null) {
            stop(L.t("Done"));
            return;
        }
        Inventory inventory = owner.getInventory();
        int[] counts = new int[STORAGE];
        for (int i = 0; i < STORAGE; i++) if (matches(inventory.getItem(i))) counts[i] = inventory.getItem(i).getCount();
        int from = SmeltLogic.whole(counts, current.left);
        if (from < 0) {
            int big = SmeltLogic.larger(counts, current.left);
            if (big < 0) {
                stop(L.t("Stopped: not enough items left"));
                return;
            }
            for (int i = 0; i < STORAGE && from < 0; i++) if (inventory.getItem(i).isEmpty()) from = i;
            if (from < 0) {
                stop(L.t("Stopped: free one inventory slot"));
                return;
            }
            split(big, from, counts[big]);
        }
        amount = inventory.getItem(from).getCount();
        previous = inventory.selected;
        if (from < 9) {
            slot = from;
            swappedWith = -1;
            select(slot);
        } else {
            // The held item takes the place of the stack, and comes back afterwards: no free slot is needed.
            slot = previous;
            swappedWith = from;
            click(from, slot, ClickType.SWAP);
        }
        retries = 0;
        state = State.SEND;
    }

    /** As with the mouse, from the side that needs the fewest clicks. */
    private static void split(int big, int empty, int count) {
        int keep = count - current.left;
        click(big, 0, ClickType.PICKUP);
        if (keep < current.left) {
            for (int i = 0; i < keep; i++) click(big, 1, ClickType.PICKUP);
            click(empty, 0, ClickType.PICKUP);
        } else {
            for (int i = 0; i < current.left; i++) click(empty, 1, ClickType.PICKUP);
            click(big, 0, ClickType.PICKUP);
        }
    }

    /** Last check, then the command. */
    private static void send() {
        if (pause > 0) {
            pause--;
            return;
        }
        if (spam + 20 > SPAM_LIMIT) return;
        ItemStack hand = owner.getInventory().getItem(slot);
        if (owner.getInventory().selected != slot || !matches(hand) || hand.getCount() != amount || amount > current.left) {
            stop(L.t("Stopped: wrong item in hand"));
            return;
        }
        answer = "";
        owner.connection.sendCommand("smelt");
        spam += 20;
        ticks = 0;
        state = State.CONFIRM;
    }

    private static void confirm() {
        ItemStack hand = owner.getInventory().getItem(slot);
        int left = matches(hand) ? hand.getCount() : 0;
        if (left >= amount) {
            if (pause > 0 && retries++ < RETRIES) {
                state = State.SEND;
            } else if (++ticks > TIMEOUT) {
                stop(answer.isEmpty() ? L.t("Stopped: the server did not smelt the item (does your rank have /smelt?)")
                        : L.t("Stopped by the server: %s").formatted(answer));
            }
            return;
        }
        int cooked = amount - left;
        done += cooked;
        current.left -= cooked;
        current.entry.chosen = Math.max(0, current.entry.chosen - cooked);
        status = progress();
        if (left > 0) {
            // The server only smelted part of it: the rest is still in hand.
            amount = left;
            retries = 0;
            state = State.SEND;
            return;
        }
        restore();
        state = State.NEXT;
        if (current.left <= 0) queue.poll();
        if (queue.isEmpty()) stop(L.t("Done"));
    }

    /** Server answer to /smelt: a requested wait is respected, the rest is used to explain a stop. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!running || state != State.CONFIRM || !event.isSystem()) return;
        String line = ChatFormatting.stripFormatting(event.getMessage().getString());
        if (line == null || ChatLogic.sender(line) != null) return;
        int seconds = SmeltLogic.wait(line);
        if (seconds > 0) pause = seconds * 20 + 5;
        if (seconds > 0 || SmeltLogic.about(line)) answer = line.trim();
    }
}
