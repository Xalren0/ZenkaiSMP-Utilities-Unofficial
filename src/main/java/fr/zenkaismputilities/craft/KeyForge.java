package fr.zenkaismputilities.craft;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.combat.FightAlert;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.item.ChestBook;
import fr.zenkaismputilities.item.FirstSlot;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.market.SellRules;
import fr.zenkaismputilities.market.SellScreen;
import fr.zenkaismputilities.ui.Ui;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Keycraft: reads the recipes of /keyforge, opens each chest within reach once to count the materials, takes just enough, crafts the keys
 * with the same action as the server button, then sells them one by one if the player chose so (SellEngine). Each step waits for the
 * server's answer. Only starts on a click; closing the menu stops it.
 */
public final class KeyForge {
    private KeyForge() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.";
    private static final int STORAGE = 36, WAIT = 100, REACH = 5, SPARE = 2, CLICKS = 4;
    /** The server silently ignores a key requested less than 250 ms after the previous one (ZenkaiExtra's PacketRate.acao). */
    private static final long PACE_MS = 600;
    /** Request without effect: sent again only once, after this number of ticks. */
    private static final int AGAIN = 60;

    /** A key of /keyforge. */
    public record Recipe(String id, String name, ItemStack icon, boolean locked, String why, List<ForgeLogic.Need> needs,
            List<String> labels) {}

    /** Chest within reach: where to click, and what it held when last opened. */
    private static final class Store {
        final BlockHitResult hit;
        final int size;
        Map<String, Integer> items = new HashMap<>();

        Store(BlockHitResult hit, int size) {
            this.hit = hit;
            this.size = size;
        }
    }

    private enum State { SCAN, PLAN, TAKE, FORGE, MADE }

    private static List<Recipe> recipes = List.of();
    private static Map<String, String> blocks = Map.of();
    private static Constructor<?> forge;
    private static Method send;
    /** Time of our /keyforge request, 0 when none. */
    private static long asked;
    /** Last key requested: the page the server sends back afterwards must not cover the sale menu. */
    private static long sentAt;

    private static boolean running;
    private static LocalPlayer owner;
    private static State state = State.SCAN;
    private static List<Store> stores = new ArrayList<>();
    private static final List<Recipe> todo = new ArrayList<>();
    private static Recipe recipe;
    private static int at, ticks, left, batch, made, unread, before, retries;
    /** Requested chest, then its menu kept off screen. */
    private static Store opening;
    private static AbstractContainerMenu menu;
    /** Inventory right before crafting: whatever appears next is the key. */
    private static List<ItemStack> held = List.of();
    private static final Map<ItemStack, Integer> keys = new LinkedHashMap<>();
    private static final Map<ItemStack, String> kinds = new HashMap<>();
    private static String status = "";

    public static boolean running() {
        return running;
    }

    public static String status() {
        return status;
    }

    public static List<Recipe> recipes() {
        return recipes;
    }

    static boolean waiting() {
        return asked > 0 && System.currentTimeMillis() - asked < 5000;
    }

    // ------------------------------------------------------------------ server recipes

    static void ask() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || waiting()) return;
        asked = System.currentTimeMillis();
        player.connection.sendCommand("keyforge");
    }

    /** True when the server page must stay closed: the request comes from us. */
    public static boolean received(Object message) {
        try {
            List<Recipe> found = new ArrayList<>();
            for (Object entry : (List<?>) Reflect.get(message, "entries")) {
                List<ForgeLogic.Need> needs = new ArrayList<>();
                List<String> labels = new ArrayList<>();
                for (Object ing : (List<?>) Reflect.call(entry, "ings")) {
                    needs.add(new ForgeLogic.Need(full((String) Reflect.call(ing, "item")), (int) Reflect.call(ing, "need")));
                    labels.add(ChatLogic.plain((String) Reflect.call(ing, "name")));
                }
                found.add(new Recipe((String) Reflect.call(entry, "id"), ChatLogic.plain((String) Reflect.call(entry, "name")),
                        icon((String) Reflect.call(entry, "icon")),
                        (boolean) Reflect.call(entry, "locked"), ChatLogic.plain((String) Reflect.call(entry, "lockText")), needs, labels));
            }
            recipes = found;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Unreadable /keyforge answer", e);
            stop(L.t("Stopped: /keyforge changed"));
            asked = 0;
            return false;
        }
        boolean ours = running || System.currentTimeMillis() - sentAt < 5000
                || waiting() && Minecraft.getInstance().screen instanceof KeyForgeScreen;
        asked = 0;
        return ours;
    }

    private static String full(String item) {
        return item.contains(":") ? item : "minecraft:" + item;
    }

    /** "item#model", like the icons of the server shops. */
    private static ItemStack icon(String text) {
        int hash = text.indexOf('#');
        ItemStack stack = Ui.icon(full(hash < 0 ? text : text.substring(0, hash)));
        if (stack.isEmpty()) return new ItemStack(Items.TRIPWIRE_HOOK);
        if (hash > 0) try {
            stack.getOrCreateTag().putInt("CustomModelData", Integer.parseInt(text.substring(hash + 1)));
        } catch (NumberFormatException ignored) {
            // An icon without a model stays readable.
        }
        return stack;
    }

    private static boolean ready() {
        if (send != null) return true;
        try {
            forge = Class.forName(EXTRA + "common.zenkai.net.ForgeKeyC2S").getConstructor(String.class);
            Method found = Class.forName(EXTRA + "common.zenkai.net.ZenkaiNet").getMethod("sendToServer", Object.class);
            Map<String, String> pairs = new HashMap<>();
            ((Map<?, ?>) Reflect.field(Class.forName(EXTRA + "client.zenkai.gui.KeyForgeScreen"), "BLOCKS").get(null))
                    .forEach((a, b) -> pairs.put((String) a, (String) b));
            blocks = pairs;
            send = found;
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("ZenkaiExtra key forge not found", e);
            return false;
        }
    }

    // ------------------------------------------------------------------ start and stop

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (running || player == null || mc.level == null) return;
        Settings s = Settings.get();
        todo.clear();
        for (Recipe r : recipes) if (s.craft.keyForge.contains(r.id) && !r.locked) todo.add(r);
        made = 0;
        String why = todo.isEmpty() ? L.t("Choose at least one key")
                : !ready() ? L.t("ZenkaiExtra changed: keys cannot be made")
                : Busy.now(mc) || player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()
                ? L.t("Not now: fight, travel or another task") : "";
        if (why.isEmpty() && s.craft.keySell) for (Recipe r : todo) if (s.craft.keyPrices.get(r.id) == null)
            why = L.t("Set the price of: %s").formatted(r.name);
        if (!why.isEmpty()) {
            status = why;
            return;
        }
        owner = player;
        keys.clear();
        kinds.clear();
        stores = nearby(mc);
        opening = null;
        menu = null;
        recipe = null;
        at = ticks = unread = retries = 0;
        left = s.craft.keyMost > 0 ? s.craft.keyMost : 640;
        state = State.SCAN;
        running = true;
        status = L.t("Reading the chests: %s/%s").formatted(0, stores.size());
    }

    public static void stop(String why) {
        if (!running) return;
        running = false;
        close();
        opening = null;
        status = why + " (" + L.t("Keys made: %s").formatted(made) + ")";
        if (owner != null) owner.displayClientMessage(Ui.text("[Zenkai] " + status), false);
    }

    /** Normal end: the crafted keys go on sale, one by one, through the usual sale menu. */
    private static void finish(String why) {
        stop(why);
        List<SellRules.Rule> plan = new ArrayList<>();
        if (Settings.get().craft.keySell) keys.forEach((key, count) -> {
            Long price = Settings.get().craft.keyPrices.get(kinds.get(key));
            if (price == null) return;
            SellRules.Rule rule = new SellRules.Rule();
            rule.look = SellRules.Look.of(key);
            rule.lot = 1;
            rule.price = price;
            rule.icon = key.copyWithCount(1).save(new CompoundTag()).toString();
            for (int i = 0; i < count; i++) plan.add(rule);
        });
        keys.clear();
        if (plan.isEmpty()) return;
        Minecraft.getInstance().setScreen(new SellScreen());
        SellEngine.start(plan);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!running) {
            // The body of another lobby would keep its whole world in memory.
            if (mc.player != owner) owner = null;
            return;
        }
        if (mc.player != owner || mc.level == null || mc.gameMode == null) {
            running = false;
            menu = null;
            status = L.t("Stopped: disconnected");
            return;
        }
        if (!(mc.screen instanceof KeyForgeScreen)) {
            stop(L.t("Stopped: menu closed"));
            return;
        }
        if (owner.isDeadOrDying() || owner.isSpectator() || FightAlert.fighting()
                || owner.containerMenu != (menu == null ? owner.inventoryMenu : menu)
                || !owner.containerMenu.getCarried().isEmpty()) {
            stop(L.t("Stopped: inventory unavailable"));
            return;
        }
        switch (state) {
            case SCAN -> scan(mc);
            case PLAN -> plan();
            case TAKE -> take(mc);
            case FORGE -> forge();
            case MADE -> confirm();
        }
    }

    // ------------------------------------------------------------------ chests

    /** Chests, barrels and shulkers the player can reach and see from here, as with the mouse. */
    private static List<Store> nearby(Minecraft mc) {
        List<Store> found = new ArrayList<>();
        BlockPos center = BlockPos.containing(owner.getEyePosition());
        for (BlockPos moving : BlockPos.betweenClosed(center.offset(-REACH, -REACH, -REACH), center.offset(REACH, REACH, REACH))) {
            BlockPos pos = moving.immutable();
            BlockState block = mc.level.getBlockState(pos);
            int size = 27;
            BlockPos other = null;
            if (block.getBlock() instanceof ChestBlock) {
                if (ChestBlock.isChestBlockedAt(mc.level, pos)) continue;
                if (block.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                    other = pos.relative(ChestBlock.getConnectedDirection(block));
                    if (ChestBlock.isChestBlockedAt(mc.level, other)) continue;
                    size = 54;
                }
            } else if (!(block.getBlock() instanceof BarrelBlock) && !(block.getBlock() instanceof ShulkerBoxBlock)) continue;
            BlockPos twin = other;
            if (found.stream().anyMatch(s -> s.hit.getBlockPos().equals(twin))) continue;
            if (Settings.get().craft.keyMine && !ChestBook.counts(mc.level, pos)
                    && (twin == null || !ChestBook.counts(mc.level, twin))) continue;
            BlockHitResult hit = seen(mc, pos);
            if (hit != null) found.add(new Store(hit, size));
        }
        return found;
    }

    private static final double[][] POINTS = {{0.5, 0.5, 0.5}, {0.5, 0.85, 0.5}, {0.5, 0.15, 0.5}, {0.1, 0.5, 0.5}, {0.9, 0.5, 0.5},
            {0.5, 0.5, 0.1}, {0.5, 0.5, 0.9}};

    private static BlockHitResult seen(Minecraft mc, BlockPos pos) {
        Vec3 eyes = owner.getEyePosition();
        double reach = mc.gameMode.getPickRange();
        for (double[] p : POINTS) {
            Vec3 aim = new Vec3(pos.getX() + p[0], pos.getY() + p[1], pos.getZ() + p[2]), way = aim.subtract(eyes).normalize();
            BlockHitResult hit = mc.level.clip(new ClipContext(eyes, eyes.add(way.scale(reach)), ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE, owner));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) return hit;
        }
        return null;
    }

    /** True when the chest is open and its content has arrived; -1 in ticks when it does not answer. */
    private static boolean open(Minecraft mc, Store store) {
        if (opening != store) {
            if (!safeHand()) {
                stop(L.t("Stopped: a key in your hand could be used on a chest"));
                return false;
            }
            opening = store;
            menu = null;
            ticks = 0;
            mc.gameMode.useItemOn(owner, InteractionHand.MAIN_HAND, store.hit);
            return false;
        }
        // 0: the server has not sent the content yet.
        if (menu != null && menu.getStateId() != 0) return true;
        ticks++;
        return false;
    }

    /** Some server chests open with a key: it must never be in hand. */
    private static boolean safeHand() {
        Inventory inventory = owner.getInventory();
        if (!key(inventory.getSelected())) return true;
        for (int i = 0; i < 9; i++) if (!key(inventory.getItem(i))) {
            inventory.selected = i;
            owner.connection.send(new ServerboundSetCarriedItemPacket(i));
            return true;
        }
        return false;
    }

    private static boolean key(ItemStack stack) {
        return stack.is(Items.TRIPWIRE_HOOK) || !stack.isEmpty() && stack.hasCustomHoverName()
                && stack.getHoverName().getString().toLowerCase(Locale.ROOT).matches(".*\\bkey\\b.*");
    }

    /** The requested chest stays off screen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onOpen(ScreenEvent.Opening event) {
        if (!running || opening == null || menu != null || !(event.getNewScreen() instanceof AbstractContainerScreen<?> screen)) return;
        AbstractContainerMenu opened = screen.getMenu();
        // A server menu (crate, shop) does not have the size of the chest: it is shown, and everything stops.
        if (owner.containerMenu != opened || !(opened instanceof ChestMenu) && !(opened instanceof ShulkerBoxMenu)
                || opened.slots.size() - STORAGE != opening.size) return;
        menu = opened;
        event.setCanceled(true);
    }

    private static void close() {
        if (menu != null && Minecraft.getInstance().player == owner && owner.containerMenu == menu) {
            owner.connection.send(new ServerboundContainerClosePacket(menu.containerId));
            owner.containerMenu = owner.inventoryMenu;
        }
        menu = null;
        opening = null;
        ticks = 0;
    }

    private static String id(ItemStack stack) {
        // A renamed or tagged item is not a material.
        return stack.isEmpty() || stack.hasTag() ? "" : String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static void read(Store store) {
        store.items = new HashMap<>();
        for (int i = 0; i < store.size; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (!id(stack).isEmpty()) store.items.merge(id(stack), stack.getCount(), Integer::sum);
        }
    }

    private static void scan(Minecraft mc) {
        if (at >= stores.size()) {
            state = State.PLAN;
            return;
        }
        status = L.t("Reading the chests: %s/%s").formatted(at + 1, stores.size());
        Store store = stores.get(at);
        if (open(mc, store)) {
            read(store);
            close();
            at++;
        } else if (running && ticks > WAIT) {
            // Protected or too slow: left aside.
            unread++;
            close();
            stores.remove(at);
        }
    }

    // ------------------------------------------------------------------ crafting

    private static void add(Map<String, Integer> stock, Recipe r, String item, int count) {
        String need = item.isEmpty() ? null : ForgeLogic.serves(item, r.needs, blocks);
        if (need != null) stock.merge(need, ForgeLogic.units(item, count, blocks), Integer::sum);
    }

    private static Map<String, Integer> mine(Recipe r) {
        Map<String, Integer> stock = new HashMap<>();
        for (int i = 0; i < STORAGE; i++) add(stock, r, id(owner.getInventory().getItem(i)), owner.getInventory().getItem(i).getCount());
        return stock;
    }

    private static Map<String, Integer> all(Recipe r) {
        Map<String, Integer> stock = mine(r);
        for (Store store : stores) store.items.forEach((item, count) -> add(stock, r, item, count));
        return stock;
    }

    /** Free slots, without counting the first one when it is reserved. */
    private static int free() {
        int free = 0;
        for (int i = FirstSlot.reserved() ? 1 : 0; i < STORAGE; i++) if (owner.getInventory().getItem(i).isEmpty()) free++;
        return free;
    }

    /** Chooses the next key and how many to make before going back to the chests. */
    private static void plan() {
        if (left <= 0) {
            finish(L.t("Done"));
            return;
        }
        String lack = "";
        while (!todo.isEmpty()) {
            recipe = todo.get(0);
            Map<String, Integer> stock = all(recipe);
            int possible = ForgeLogic.possible(recipe.needs, stock, left);
            if (possible > 0) {
                int ready = ForgeLogic.possible(recipe.needs, mine(recipe), possible);
                if (ready == 0 && free() <= SPARE) {
                    finish(L.t("Stopped: inventory full"));
                    return;
                }
                batch = ready > 0 ? ready : ForgeLogic.batch(recipe.needs, blocks, free() - SPARE, possible);
                state = ready > 0 ? State.FORGE : State.TAKE;
                at = ticks = 0;
                return;
            }
            ForgeLogic.Need need = ForgeLogic.missing(recipe.needs, stock);
            if (need != null) for (int i = 0; i < recipe.needs.size(); i++) if (recipe.needs.get(i).item().equals(need.item())) {
                lack = L.t("Missing for %s: %s %s").formatted(recipe.name, need.count(), recipe.labels.get(i));
            }
            todo.remove(0);
        }
        finish(unread > 0 && !lack.isEmpty() ? lack + ". " + L.t("Chests that did not open: %s").formatted(unread)
                : lack.isEmpty() ? L.t("Done") : lack);
    }

    private static boolean useful(Store store) {
        Map<String, Integer> have = mine(recipe);
        for (String item : store.items.keySet()) if (lack(have, item) > 0) return true;
        return false;
    }

    /** Units still missing for the batch, for the ingredient this item fills. */
    private static int lack(Map<String, Integer> have, String item) {
        String need = ForgeLogic.serves(item, recipe.needs, blocks);
        if (need == null) return 0;
        for (ForgeLogic.Need n : recipe.needs) if (n.item().equals(need)) return n.count() * batch - have.getOrDefault(need, 0);
        return 0;
    }

    private static void take(Minecraft mc) {
        status = L.t("Taking materials: %s").formatted(recipe.name);
        while (opening == null && at < stores.size() && !useful(stores.get(at))) at++;
        if (at >= stores.size()) {
            // The content may have changed since it was read: the count is done once more, with what is really left.
            if (ForgeLogic.possible(recipe.needs, mine(recipe), 1) == 0) {
                if (free() <= SPARE) finish(L.t("Stopped: inventory full"));
                else if (++retries > 2) stop(L.t("Stopped: the chests changed"));
                else state = State.PLAN;
                return;
            }
            state = State.PLAN;
            return;
        }
        Store store = stores.get(at);
        if (!open(mc, store)) {
            if (running && ticks > WAIT) {
                close();
                stores.remove(at);
            }
            return;
        }
        for (int click = 0; click < CLICKS; click++) {
            if (free() > SPARE && pull(store)) continue;
            read(store);
            close();
            at++;
            return;
        }
    }

    /** Takes a useful stack, blocks first: they take less room. */
    private static boolean pull(Store store) {
        Map<String, Integer> have = mine(recipe);
        int best = -1;
        for (int i = 0; i < store.size; i++) {
            String item = id(menu.getSlot(i).getItem());
            if (item.isEmpty() || lack(have, item) <= 0) continue;
            if (best < 0 || blocks.containsValue(item) && !blocks.containsValue(id(menu.getSlot(best).getItem()))) best = i;
        }
        if (best < 0) return false;
        ItemStack wanted = menu.getSlot(best).getItem().copy();
        click(best);
        for (int pass = 0; pass < 2 && !menu.getCarried().isEmpty(); pass++) {
            // In a chest, the 27 slots of the player come first, then their hotbar.
            for (int i = store.size; i < store.size + STORAGE && !menu.getCarried().isEmpty(); i++) {
                if (i == store.size + 27 && FirstSlot.reserved()) continue;
                ItemStack stack = menu.getSlot(i).getItem();
                if (pass == 0 ? ItemStack.isSameItemSameTags(stack, wanted) && stack.getCount() < stack.getMaxStackSize()
                        : stack.isEmpty()) click(i);
            }
        }
        if (!menu.getCarried().isEmpty()) click(best);
        return true;
    }

    private static void click(int slot) {
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, ClickType.PICKUP, owner);
    }

    /** Materials of the key in the inventory, in units. */
    private static int total() {
        return mine(recipe).values().stream().mapToInt(n -> n).sum();
    }

    private static void forge() {
        if (left <= 0 || ForgeLogic.possible(recipe.needs, mine(recipe), 1) == 0) {
            state = State.PLAN;
            return;
        }
        if (free() < 1) {
            finish(L.t("Stopped: inventory full"));
            return;
        }
        if (System.currentTimeMillis() - sentAt < PACE_MS) return;
        held = new ArrayList<>();
        for (int i = 0; i < STORAGE; i++) held.add(owner.getInventory().getItem(i).copy());
        before = total();
        if (!request()) return;
        ticks = 0;
        state = State.MADE;
        status = L.t("Making: %s").formatted(recipe.name) + " (" + made + ")";
    }

    private static boolean request() {
        try {
            send.invoke(null, forge.newInstance(recipe.id));
            sentAt = System.currentTimeMillis();
            return true;
        } catch (ReflectiveOperationException e) {
            stop(L.t("Stopped: /keyforge changed"));
            return false;
        }
    }

    private static int count(List<ItemStack> list, ItemStack like) {
        int count = 0;
        for (ItemStack stack : list) if (ItemStack.isSameItemSameTags(stack, like)) count += stack.getCount();
        return count;
    }

    /** The key is made when the materials are gone and a new item has arrived. */
    private static void confirm() {
        int cost = recipe.needs.stream().mapToInt(ForgeLogic.Need::count).sum();
        List<ItemStack> now = owner.getInventory().items;
        ItemStack fresh = ItemStack.EMPTY;
        for (ItemStack stack : now) {
            if (stack.isEmpty() || !id(stack).isEmpty() && ForgeLogic.serves(id(stack), recipe.needs, blocks) != null) continue;
            if (count(now, stack) > count(held, stack)) fresh = stack;
        }
        if (total() > before - cost || fresh.isEmpty()) {
            if (++ticks == AGAIN && total() == before && fresh.isEmpty()) request();
            else if (ticks > WAIT + AGAIN) stop(L.t("Stopped: the server did not make the key"));
            return;
        }
        ItemStack key = null;
        for (ItemStack known : keys.keySet()) if (ItemStack.isSameItemSameTags(known, fresh)) key = known;
        int gained = count(now, fresh) - count(held, fresh);
        if (key == null) key = fresh.copyWithCount(1);
        keys.merge(key, gained, Integer::sum);
        kinds.put(key, recipe.id);
        made += gained;
        left--;
        retries = 0;
        state = State.FORGE;
    }

    /** Button on the server's /keyforge page, in an empty corner. It does not draw added buttons: we do it ourselves. */
    private static Market.Button button;

    private static boolean page(Screen screen) {
        return screen.getClass().getName().equals(EXTRA + "client.zenkai.gui.KeyForgeScreen");
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!page(event.getScreen())) return;
        button = new Market.Button(event.getScreen().width - 90, event.getScreen().height - 22, 84, 16, () -> "Keycraft",
                () -> Minecraft.getInstance().setScreen(new KeyForgeScreen())).icon("minecraft:tripwire_hook").tip(L.t(
                "Makes the keys by itself with the materials of nearby chests. Added by %s.").formatted(ZenkaiSMPUtilities.NAME));
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (button != null && page(event.getScreen()))
            button.render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (button != null && page(event.getScreen()) && button.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton()))
            event.setCanceled(true);
    }
}
