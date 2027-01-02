package fr.zenkaismputilities.craft;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.item.ChestBook;
import fr.zenkaismputilities.item.FirstSlot;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.world.Planets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Ingots and others to blocks: sends /craft, keeps the crafting table off screen, requests the recipe like the recipe book, takes the
 * blocks and closes. Each step waits for the server's answer. Reversible recipes, plus
 * glowstone and quartz, which the player chooses.
 */
public final class BlockEngine {
    private BlockEngine() {}

    private static final int STORAGE = 36, TIMEOUT = 100, SPAM_LIMIT = 40;
    /** FIRST: first hotbar slot, in the crafting table. AFTER: ticks during which the server may still give the grid back after closing. */
    private static final int RESULT = 0, GRID = 9, FIRST = 37, AFTER = 40;

    /** Four items for a block that never gives them back: never packed without the player's choice or the option. */
    private static final Set<Item> ONE_WAY = Set.of(Items.GLOWSTONE_DUST, Items.QUARTZ);

    /** cost: items for a block, nine or four. */
    private record Recipe(RecipeHolder<CraftingRecipe> holder, ItemStack block, int cost) {}

    private static final class Job {
        final SmeltEngine.Entry entry;
        int left;

        Job(SmeltEngine.Entry entry, int left) {
            this.entry = entry;
            this.left = left;
        }
    }

    private enum State { SEND, OPEN, NEXT, BURST, PLACED, TAKEN, PICK, DROP, LAY, CLEAR }

    private static final Map<Item, Recipe> RECIPES = new HashMap<>();
    private static final Recipe NONE = new Recipe(null, ItemStack.EMPTY, 1);
    private static List<SmeltEngine.Entry> entries = new ArrayList<>();
    private static final Deque<Job> queue = new ArrayDeque<>();
    private static State state = State.SEND;
    private static boolean running, automatic, skipped;
    private static LocalPlayer owner, known;
    /** Player (hence server) for whom the automatic mode failed: it does not insist. */
    private static LocalPlayer refused;
    private static CraftingMenu menu;
    /** Crafting table opened by the player: it stays open at the end. */
    private static boolean own;
    /** /craft already worked, even if the server does not announce it. */
    private static boolean proved;
    /** Crafts of the current batch of a saved recipe. */
    private static int batch, calm;
    private static boolean saved;
    private static int ticks, pause, spam, done, planned, wanted, before;
    private static String status = "", answer = "";
    /** Reserved and empty first slot: it must stay so (FirstSlot). */
    private static boolean vacant;
    private static int settle, moves, after;
    /** Items of this job: the only ones removed from the first slot. */
    private static final Set<Item> touched = new HashSet<>();

    public static boolean running() {
        return running;
    }

    static String status() {
        return status;
    }

    /** The server only sends allowed commands: /craft comes with the Patroller rank and above. */
    static boolean allowed() {
        LocalPlayer player = Minecraft.getInstance().player;
        return proved || player != null && player.connection.getCommands().getRoot().getChild("craft") != null;
    }

    static List<SmeltEngine.Entry> entries() {
        return entries;
    }

    static void forgetRecipes() {
        RECIPES.clear();
    }

    /** The player has just touched the option: a former refusal is forgotten. */
    public static void retry() {
        refused = null;
    }

    private static Recipe recipe(ItemStack stack) {
        // A customised item does not go into a block: it would lose its name.
        if (stack.isEmpty() || stack.hasTag() || stack.getMaxStackSize() == 1) return NONE;
        Recipe found = RECIPES.get(stack.getItem());
        if (found == null) RECIPES.put(stack.getItem(), found = search(stack));
        return found;
    }

    /** Nine of the same item give a block, and that block gives the nine back; or one of the blocks of ONE_WAY. */
    private static Recipe search(ItemStack stack) {
        var level = Minecraft.getInstance().level;
        if (level == null) return NONE;
        boolean oneWay = ONE_WAY.contains(stack.getItem());
        var all = level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        for (RecipeHolder<CraftingRecipe> holder : all) {
            CraftingRecipe recipe = holder.value();
            var parts = recipe.getIngredients();
            if (recipe.isSpecial() || parts.size() != (oneWay ? BlockLogic.SMALL : BlockLogic.COST)
                    || !parts.stream().allMatch(part -> part.test(stack))) continue;
            ItemStack block = recipe.getResultItem(level.registryAccess());
            if (block.getCount() != 1 || block.hasTag()) continue;
            if (oneWay) return new Recipe(holder, block, BlockLogic.SMALL);
            for (RecipeHolder<CraftingRecipe> undo : all) {
                var from = undo.value().getIngredients();
                if (undo.value().isSpecial() || from.size() != 1 || !from.get(0).test(block)) continue;
                ItemStack back = undo.value().getResultItem(level.registryAccess());
                if (back.is(stack.getItem()) && back.getCount() == GRID) return new Recipe(holder, block, BlockLogic.COST);
            }
        }
        return NONE;
    }

    /** Reads the inventory again. Quantities are in blocks. */
    static void refresh() {
        List<SmeltEngine.Entry> fresh = new ArrayList<>();
        LocalPlayer player = Minecraft.getInstance().player;
        for (int i = 0; player != null && i < STORAGE; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            Recipe recipe = recipe(stack);
            if (recipe == NONE || find(fresh, stack) != null) continue;
            int have = count(player.getInventory(), stack.getItem()) / recipe.cost();
            if (have == 0) continue;
            SmeltEngine.Entry entry = find(entries, stack);
            if (entry == null) entry = new SmeltEngine.Entry(stack.copyWithCount(1), recipe.block().copy());
            entry.have = have;
            entry.stored = ChestBook.any() ? (count(player.getInventory(), stack.getItem()) + ChestBook.count(entry.stack)) / recipe.cost() : 0;
            fresh.add(entry);
        }
        if (!running) for (SmeltEngine.Entry entry : fresh) entry.chosen = Math.min(entry.chosen, entry.have);
        entries = fresh;
    }

    /** False for what "everything" and the automatic mode leave alone. */
    private static boolean packs(Item item) {
        return Settings.get().craft.oneWayBlocks || !ONE_WAY.contains(item);
    }

    private static SmeltEngine.Entry find(List<SmeltEngine.Entry> list, ItemStack stack) {
        for (SmeltEngine.Entry entry : list) if (entry.stack.is(stack.getItem())) return entry;
        return null;
    }

    private static int count(Inventory inventory, Item item) {
        int count = 0;
        for (int i = 0; i < STORAGE; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item) && !stack.hasTag()) count += stack.getCount();
        }
        return count;
    }

    /** Room left in the stacks already started of this item. */
    private static int room(Inventory inventory, Item item) {
        int room = 0;
        for (int i = 0; i < STORAGE; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item) && !stack.hasTag()) room += stack.getMaxStackSize() - stack.getCount();
        }
        return room;
    }

    private static int free(Inventory inventory) {
        int free = 0;
        for (int i = FirstSlot.reserved() ? 1 : 0; i < STORAGE; i++) if (inventory.getItem(i).isEmpty()) free++;
        return free;
    }

    static int total(boolean all) {
        int total = 0;
        for (SmeltEngine.Entry entry : entries) total += !all ? entry.chosen : packs(entry.stack.getItem()) ? entry.have : 0;
        return total;
    }

    /** Turn everything into blocks in the crafting table opened by the player, without /craft. */
    private static void startAt(CraftingMenu table) {
        refresh();
        if (occupied() || total(true) == 0 || Minecraft.getInstance().player.containerMenu != table) return;
        fill(true);
        begin(false);
        menu = table;
        own = true;
        state = State.NEXT;
    }

    /** Saved recipes. */
    static void startSaved(boolean all) {
        CraftBook.refresh();
        if (busy() || CraftBook.total(all) == 0) return;
        queue.clear();
        for (CraftBook.Saved entry : CraftBook.entries()) {
            if (all) entry.chosen = entry.have;
            if (entry.chosen > 0) queue.add(new Job(entry, entry.chosen));
        }
        begin(false);
    }

    static void start(boolean all) {
        refresh();
        if (busy() || total(all) == 0) return;
        fill(all);
        begin(false);
    }

    private static void fill(boolean all) {
        queue.clear();
        for (SmeltEngine.Entry entry : entries) {
            if (all) entry.chosen = packs(entry.stack.getItem()) ? entry.have : 0;
            if (entry.chosen > 0) queue.add(new Job(entry, entry.chosen));
        }
    }

    private static boolean busy() {
        LocalPlayer player = Minecraft.getInstance().player;
        return occupied() || player.containerMenu != player.inventoryMenu;
    }

    private static boolean occupied() {
        LocalPlayer player = Minecraft.getInstance().player;
        return running || VaultRun.running() || SmeltEngine.running() || SellEngine.running() || player == null
                || player.isDeadOrDying() || player.isSpectator()
                || !player.containerMenu.getCarried().isEmpty();
    }

    private static void begin(boolean auto) {
        owner = Minecraft.getInstance().player;
        automatic = auto;
        planned = queue.stream().mapToInt(job -> job.left).sum();
        running = true;
        skipped = false;
        menu = null;
        own = false;
        done = pause = ticks = calm = settle = moves = after = 0;
        vacant = false;
        touched.clear();
        state = State.SEND;
        status = progress();
    }

    private static String progress() {
        return L.t("Crafted: %s/%s").formatted(done, planned);
    }

    /** Full inventory, more than two slots of items that pack into blocks (raw ores included), and at least one slot to gain. */
    private static void automatic(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (!Settings.get().craft.autoBlocks || player == null || player == refused || mc.gameMode == null || player.isCreative()) return;
        if (!Popup.room(mc) && !(mc.screen instanceof SmeltScreen) || PhotoMode.active()) return;
        Inventory inventory = player.getInventory();
        // The reserved first slot always stays empty: the inventory is full without it.
        if (free(inventory) > 0 || busy() || !allowed()) return;
        if (player != known) {
            // New server: its recipes may change.
            known = player;
            forgetRecipes();
        }
        queue.clear();
        // Loot on its way takes every slot a recipe placed by hand frees, and the result would have no room.
        boolean loot = Planets.delivering();
        CraftBook.refresh();
        if (!loot) for (CraftBook.Saved recipe : CraftBook.entries()) {
            if (recipe.source.auto && CraftBook.batch(inventory, recipe, recipe.have) > 0) queue.add(new Job(recipe, recipe.have));
        }
        int slots = 0;
        for (int i = 0; i < STORAGE; i++) {
            if (recipe(inventory.getItem(i)) != NONE && packs(inventory.getItem(i).getItem())) slots++;
        }
        refresh();
        if (slots > BlockLogic.SLOTS) for (SmeltEngine.Entry entry : entries) {
            int used = 0;
            Item item = entry.stack.getItem();
            if (!packs(item) || loot && !known(recipe(entry.stack))) continue;
            for (int i = 0; i < STORAGE; i++) if (inventory.getItem(i).is(item) && !inventory.getItem(i).hasTag()) used++;
            if (BlockLogic.freed(count(inventory, item), recipe(entry.stack).cost(), used, entry.stack.getMaxStackSize(),
                    room(inventory, entry.result.getItem())) > 0) {
                queue.add(new Job(entry, entry.have));
            }
        }
        if (!queue.isEmpty()) begin(true);
    }

    public static void stop(String why) {
        if (!running) return;
        running = false;
        queue.clear();
        close();
        status = why + " (" + progress() + ")";
        if (automatic) {
            if (done > 0) Minecraft.getInstance().gui.setOverlayMessage(Ui.text(progress()), false);
        } else owner.displayClientMessage(Ui.text("[Zenkai] " + status), false);
    }

    /** Stopped because the server does not follow: the automatic mode waits for the next server or a click from the player. */
    private static void fail(String why) {
        if (automatic) {
            refused = owner;
            owner.displayClientMessage(Ui.text("[Zenkai] " + L.t("Automatic blocks paused: %s").formatted(why)), false);
        }
        stop(why);
    }

    /** The recipe book places nine items at once, for the recipes the player has unlocked. */
    private static boolean known(Recipe recipe) {
        return recipe.cost() == GRID && recipe.holder() != null && owner().getRecipeBook().contains(recipe.holder());
    }

    private static LocalPlayer owner() {
        return Minecraft.getInstance().player;
    }

    /** Puts the grid and the held stack back in the inventory: the server throws on the ground what has no room when the table closes. */
    private static boolean gaveBack() {
        put(menu, vacant ? FIRST : -1, GRID + 1, GRID + STORAGE);
        for (int i = 1; i <= GRID; i++) if (!cell(i).isEmpty()) click(i, ClickType.QUICK_MOVE);
        if (!menu.getCarried().isEmpty()) return false;
        for (int i = 1; i <= GRID; i++) if (!cell(i).isEmpty()) return false;
        return true;
    }

    /** Closes the crafting table without closing the player's screen. With items that have no room, shows it instead: nothing is lost. */
    private static void close() {
        if (!own && menu != null && Minecraft.getInstance().player == owner && owner.containerMenu == menu) {
            if (!gaveBack()) {
                Minecraft.getInstance().setScreen(new CraftingScreen(menu, owner.getInventory(), Ui.text(L.t("Make room first"))));
                owner.displayClientMessage(Ui.text("[Zenkai] " + L.t(
                        "Your inventory is full and items are still on this crafting table. Make room before closing it, or they fall on the ground.")), false);
                refused = owner;
                menu = null;
                return;
            }
            owner.connection.send(new ServerboundContainerClosePacket(menu.containerId));
            owner.containerMenu = owner.inventoryMenu;
            after = vacant ? AFTER : 0;
            settle = 0;
        }
        menu = null;
    }

    /** Wait before trusting a slot: the game guesses the result of a click before the server's answer. */
    private static int settled() {
        var info = owner.connection.getPlayerInfo(owner.getUUID());
        return 6 + (info == null ? 0 : Math.min(1000, Math.max(0, info.getLatency())) / 25);
    }

    /** Keeps the reserved first slot empty: Shift + click and the returned grid put items there. True when everything is in order. */
    private static boolean tidy() {
        if (!vacant || cell(FIRST).isEmpty() || moves >= 3) {
            vacant = FirstSlot.reserved() && cell(FIRST).isEmpty();
            settle = moves = 0;
            return true;
        }
        if (++settle < settled()) return false;
        settle = 0;
        moves++;
        empty(menu, FIRST, GRID + 1, GRID + STORAGE);
        return false;
    }

    /** Moves a slot elsewhere in the inventory, or puts it back when there is no room. */
    private static void empty(AbstractContainerMenu open, int slot, int from, int to) {
        click(open, slot);
        put(open, slot, from, to);
        if (!open.getCarried().isEmpty()) click(open, slot);
    }

    /** Puts down what is held: same stack first, then an empty slot, never the avoided slot. */
    private static void put(AbstractContainerMenu open, int avoided, int from, int to) {
        for (int pass = 0; pass < 2 && !open.getCarried().isEmpty(); pass++) {
            for (int i = from; i <= to && !open.getCarried().isEmpty(); i++) {
                if (i == avoided) continue;
                ItemStack stack = open.getSlot(i).getItem();
                if (pass == 0 ? CraftBook.same(stack, open.getCarried()) && stack.getCount() < stack.getMaxStackSize() : stack.isEmpty())
                    click(open, i);
            }
        }
    }

    private static void click(AbstractContainerMenu open, int slot) {
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(open.containerId, slot, 0, ClickType.PICKUP, owner);
    }

    /** Crafting table closed: the server may have returned the grid into the first slot. */
    private static void afterwards(Minecraft mc) {
        after--;
        if (mc.player != owner || mc.gameMode == null || owner.containerMenu != owner.inventoryMenu
                || !owner.containerMenu.getCarried().isEmpty()
                || mc.screen instanceof AbstractContainerScreen || SmeltEngine.running() || SellEngine.running() || !FirstSlot.reserved()) {
            after = 0;
            return;
        }
        ItemStack first = owner.getInventory().getItem(0);
        if (first.isEmpty()) return;
        if (!touched.contains(first.getItem())) after = 0;
        else if (++settle >= settled()) {
            after = 0;
            empty(owner.inventoryMenu, InventoryMenu.USE_ROW_SLOT_START, InventoryMenu.INV_SLOT_START, InventoryMenu.USE_ROW_SLOT_END - 1);
        }
    }

    /** The requested crafting table stays off screen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onOpen(ScreenEvent.Opening event) {
        if (!running || state != State.OPEN || !(event.getNewScreen() instanceof CraftingScreen screen)) return;
        CraftingMenu opened = screen.getMenu();
        if (owner.containerMenu != opened) return;
        menu = opened;
        event.setCanceled(true);
    }

    /** Button above the crafting table, in the same place as the one of /ah: useful without /craft. */
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!Settings.get().craft.blockButton || !(event.getScreen() instanceof CraftingScreen screen)) return;
        CraftingMenu table = screen.getMenu();
        forgetRecipes();
        refresh();
        String label = L.t("Everything into blocks"), keep = L.t("Save this recipe");
        int bw = Ui.width(label) + 26, kw = Ui.width(keep) + 26, left = (screen.width - bw - kw - 4) / 2;
        event.addListener(new Market.Button(left + bw + 4, screen.height / 2 - 83 - 20, kw, 16,
                () -> saved ? L.t("Recipe saved") : keep, () -> {
            CraftBook.save(table);
            saved = true;
        }).icon("minecraft:knowledge_book").lit(() -> saved)
                .usable(() -> !running && !saved && !CraftBook.full() && !table.getSlot(RESULT).getItem().isEmpty()).tip(L.t(
                "Place a recipe, then click: it joins the Recipes tab of your workshop (/%s). Added by %s.")
                .formatted(ModCommands.BLOCKS, ZenkaiSMPUtilities.NAME)));
        event.addListener(new Market.Button(left, screen.height / 2 - 83 - 20, bw, 16,
                () -> running ? L.t("STOP") : label, () -> {
            if (running) stop(L.t("Stopped"));
            else startAt(table);
        }).icon("minecraft:iron_block").usable(() -> running || total(true) > 0).tip(L.t(
                "Ingots, gems, coal... in your inventory become blocks. Added by %s.").formatted(ZenkaiSMPUtilities.NAME)));
    }

    private static void click(int slot, ClickType type) {
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, type, owner);
    }

    public static void tick(Minecraft mc) {
        if (spam > 0) spam--;
        if (!running) {
            // The body of another lobby would keep its whole world in memory.
            if (mc.player != owner) owner = null;
            if (mc.player != refused) refused = null;
            if (after > 0) {
                afterwards(mc);
                if (after > 0) return;
            }
            if (mc.screen instanceof CraftingScreen screen) {
                refresh();
                saved = CraftBook.known(screen.getMenu());
            }
            automatic(mc);
            return;
        }
        if (mc.player != owner || mc.level == null) {
            running = false;
            queue.clear();
            menu = null;
            status = L.t("Stopped: disconnected");
            return;
        }
        boolean shown = own ? mc.screen instanceof CraftingScreen : mc.screen instanceof SmeltScreen || automatic
                && (mc.screen == null || mc.screen instanceof ChatScreen);
        if (!shown) {
            stop(L.t("Stopped: menu closed"));
            return;
        }
        if (owner.isDeadOrDying() || owner.isSpectator() || owner.containerMenu != (menu == null ? owner.inventoryMenu : menu)) {
            stop(L.t("Stopped: inventory unavailable"));
            return;
        }
        if (calm > 0) {
            calm--;
            return;
        }
        switch (state) {
            case SEND -> send();
            case OPEN -> opened();
            case NEXT -> place();
            case BURST -> burst();
            case PLACED -> take();
            case TAKEN -> taken();
            case PICK -> pick();
            case DROP -> dropped();
            case LAY -> lay();
            case CLEAR -> clear();
        }
    }

    private static void next(State wantedState) {
        state = wantedState;
        ticks = 0;
    }

    private static void send() {
        if (pause > 0) {
            pause--;
            return;
        }
        if (spam + 20 > SPAM_LIMIT || !Busy.settled()) return;
        answer = "";
        owner.connection.sendCommand("craft");
        spam += 20;
        next(State.OPEN);
    }

    private static void opened() {
        if (menu != null) {
            proved = true;
            next(State.NEXT);
        } else if (pause > 0) next(State.SEND);
        else if (++ticks > TIMEOUT) {
            fail(answer.isEmpty() ? L.t("no crafting table opened (does your rank have /craft?)") : answer);
        }
    }

    private static ItemStack cell(int slot) {
        return menu.getSlot(slot).getItem();
    }

    /** Blocks ready in the grid: the smallest of the nine slots, 0 when it is not filled as it should be. */
    private static int ready(SmeltEngine.Entry entry) {
        int least = Integer.MAX_VALUE;
        for (int i = 1; i <= GRID; i++) {
            ItemStack stack = cell(i);
            if (!stack.is(entry.stack.getItem()) || stack.hasTag()) return 0;
            least = Math.min(least, stack.getCount());
        }
        return cell(RESULT).is(entry.result.getItem()) ? least : 0;
    }

    private static boolean gridEmpty() {
        for (int i = RESULT; i <= GRID; i++) if (!cell(i).isEmpty()) return false;
        return true;
    }

    /** Fills the grid to the maximum, like Shift + click in the recipe book. */
    private static void place() {
        if (!tidy()) return;
        Job job = queue.peek();
        if (job == null) {
            stop(skipped ? L.t("Done, except what had no room") : L.t("Done"));
            return;
        }
        touched.add(job.entry.stack.getItem());
        touched.add(job.entry.result.getItem());
        if (job.entry instanceof CraftBook.Saved recipe) {
            for (CraftBook.Part part : recipe.parts) touched.add(part.stack().getItem());
            batch = CraftBook.batch(owner.getInventory(), recipe, job.left);
            if (batch == 0) skip();
            else next(State.LAY);
            return;
        }
        Recipe recipe = recipe(job.entry.stack);
        // A recipe done earlier may have taken part of the ingots.
        job.left = Math.min(job.left, count(owner.getInventory(), job.entry.stack.getItem()) / recipe.cost());
        if (recipe == NONE || job.left <= 0) {
            queue.poll();
            return;
        }
        if (!known(recipe)) {
            // Recipe not unlocked yet: the server would refuse the book, so items are placed by hand. Blocks of four always are.
            queue.poll();
            queue.addFirst(new Job(CraftBook.byHand(job.entry.stack, recipe.block(), recipe.cost()), job.left));
            job.entry.chosen = 0;
            return;
        }
        int all = count(owner.getInventory(), job.entry.stack.getItem()) / GRID;
        if (automatic) {
            // Loot that came meanwhile goes too.
            planned += all - job.left;
            job.left = all;
        }
        before = count(owner.getInventory(), job.entry.result.getItem());
        Minecraft.getInstance().gameMode.handlePlaceRecipe(menu.containerId, recipe.holder(), true);
        if (job.left < all) {
            next(State.PLACED);
            return;
        }
        // Everything goes: the blocks are taken in the same breath. Waiting for the answer would leave the freed slots to the loot of a
        // planet, which the server delivers as soon as there is room, and the blocks would end on the ground.
        wanted = Math.min(all, job.entry.stack.getMaxStackSize());
        click(RESULT, ClickType.QUICK_MOVE);
        next(State.BURST);
    }

    private static void burst() {
        Job job = queue.peek();
        int made = count(owner.getInventory(), job.entry.result.getItem()) - before;
        if (gridEmpty() && made >= wanted) made();
        else if (++ticks <= settled() + 10) return;
        else if (gridEmpty() && made > 0) {
            wanted = made;
            made();
        } else if (ready(job.entry) > 0) next(State.PLACED);
        else if (ticks > TIMEOUT) fail(L.t("the server did not craft it"));
    }

    private static void take() {
        if (queue.peek().entry instanceof CraftBook.Saved recipe) {
            takeSaved(recipe);
            return;
        }
        Job job = queue.peek();
        int ready = ready(job.entry);
        if (ready == 0) {
            late();
            return;
        }
        Inventory inventory = owner.getInventory();
        Item item = job.entry.stack.getItem(), block = job.entry.result.getItem();
        wanted = Math.min(ready, job.left);
        if (!BlockLogic.fits(free(inventory), wanted, room(inventory, block), (ready - wanted) * GRID, room(inventory, item),
                job.entry.stack.getMaxStackSize())) {
            skip();
            return;
        }
        before = count(inventory, block);
        if (wanted == ready) {
            click(RESULT, ClickType.QUICK_MOVE);
            next(State.TAKEN);
        } else {
            // Exact quantity: block by block, each click waits for the server to prepare the next one.
            next(State.PICK);
            pick();
        }
    }

    /** Places the ingredients by hand: no recipe book, so any recipe works, even one specific to the server. One stack per pass. */
    private static void lay() {
        CraftBook.Saved recipe = (CraftBook.Saved) queue.peek().entry;
        for (CraftBook.Part part : recipe.parts) {
            if (missing(part).length == 0) continue;
            for (int i = GRID + 1; i <= GRID + STORAGE; i++) {
                if (!CraftBook.same(cell(i), part.stack())) continue;
                click(i, ClickType.PICKUP);
                int clicks = 2 + spread(part);
                if (!menu.getCarried().isEmpty()) click(i, ClickType.PICKUP);
                // Servers cut the connection beyond about 70 packets per second.
                calm = clicks / 3;
                return;
            }
            fail(L.t("an ingredient is missing"));
            return;
        }
        next(State.PLACED);
    }

    /** Grid slots where this ingredient is still missing. */
    private static int[] missing(CraftBook.Part part) {
        return Arrays.stream(part.cells()).map(i -> i + 1).filter(i -> cell(i).getCount() < batch).toArray();
    }

    private static int spread(CraftBook.Part part) {
        int clicks = 0;
        int[] cells;
        while (!menu.getCarried().isEmpty() && clicks < 80 && (cells = missing(part)).length > 0) {
            int need = batch;
            for (int cell : cells) need = Math.min(need, batch - cell(cell).getCount());
            if (cells.length > 1 && CraftLogic.share(menu.getCarried().getCount(), cells.length, need) > 1) {
                drag(-999, 0);
                for (int cell : cells) drag(cell, 1);
                drag(-999, 2);
                clicks += cells.length + 2;
            } else for (int cell : cells) {
                if (menu.getCarried().isEmpty()) break;
                Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, cell, 1, ClickType.PICKUP, owner);
                clicks++;
            }
        }
        return clicks;
    }

    /** Drag while holding left click: the stack is shared between the slots. */
    private static void drag(int slot, int step) {
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, slot,
                AbstractContainerMenu.getQuickcraftMask(step, 0), ClickType.QUICK_CRAFT, owner);
    }

    private static void takeSaved(CraftBook.Saved recipe) {
        ItemStack result = cell(RESULT);
        boolean right = result.is(recipe.result.getItem()) && result.getCount() == recipe.result.getCount();
        for (int i = 0; i < GRID && right; i++) right = CraftBook.same(cell(i + 1), recipe.grid[i]);
        if (!right) {
            late();
            return;
        }
        wanted = batch;
        before = all(result.getItem());
        click(RESULT, ClickType.QUICK_MOVE);
        next(State.TAKEN);
    }

    private static int all(Item item) {
        int count = 0;
        for (int i = 0; i < STORAGE; i++) if (owner.getInventory().getItem(i).is(item)) count += owner.getInventory().getItem(i).getCount();
        return count;
    }

    /** Gives back what the recipe leaves in the grid (empty bucket...). */
    private static void clear() {
        if (gridEmpty()) {
            next(State.NEXT);
            return;
        }
        if (ticks == 0) for (int i = 1; i <= GRID; i++) if (!cell(i).isEmpty()) click(i, ClickType.QUICK_MOVE);
        late();
    }

    private static void skip() {
        skipped = true;
        queue.poll();
        next(State.NEXT);
    }

    private static void late() {
        if (++ticks > TIMEOUT) fail(L.t("the server did not craft it"));
    }

    private static void taken() {
        if (queue.peek().entry instanceof CraftBook.Saved recipe) {
            if (all(recipe.result.getItem()) < before + wanted * recipe.result.getCount()) {
                late();
                return;
            }
            made();
            next(State.CLEAR);
            return;
        }
        if (!gridEmpty() || count(owner.getInventory(), queue.peek().entry.result.getItem()) < before + wanted) {
            late();
            return;
        }
        made();
    }

    private static void pick() {
        ItemStack held = menu.getCarried();
        if (held.getCount() >= wanted) {
            put(menu, vacant ? FIRST : -1, GRID + 1, GRID + STORAGE);
            next(State.DROP);
        } else if (cell(RESULT).is(queue.peek().entry.result.getItem())) {
            click(RESULT, ClickType.PICKUP);
            ticks = 0;
        } else late();
    }

    private static void dropped() {
        if (menu.getCarried().isEmpty() && count(owner.getInventory(), queue.peek().entry.result.getItem()) >= before + wanted) made();
        else late();
    }

    private static void made() {
        Job job = queue.peek();
        done += wanted;
        job.left -= wanted;
        job.entry.chosen = Math.max(0, job.entry.chosen - wanted);
        status = progress();
        if (job.left <= 0) queue.poll();
        next(State.NEXT);
    }

    /** Server answer to /craft: a requested wait is respected, the rest is used to explain a stop. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!running || state != State.OPEN || !event.isSystem()) return;
        String line = ChatFormatting.stripFormatting(event.getMessage().getString());
        if (line == null || ChatLogic.sender(line) != null) return;
        int seconds = SmeltLogic.wait(line);
        if (seconds > 0) pause = seconds * 20 + 5;
        if (seconds > 0 || BlockLogic.about(line)) answer = line.trim();
    }
}
