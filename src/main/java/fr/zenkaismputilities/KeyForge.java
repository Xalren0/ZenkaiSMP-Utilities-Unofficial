package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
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

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keycraft : lit les recettes de /keyforge, ouvre une fois chaque coffre à portée pour compter les matériaux, en prend
 * juste assez, fabrique les clés par la même action que le bouton du serveur, puis les vend une par une si le joueur l'a
 * choisi (SellEngine). Chaque étape attend la réponse du serveur. Ne part que sur un clic ; fermer le menu l'arrête.
 */
public final class KeyForge {
    private KeyForge() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.";
    private static final int STORAGE = 36, WAIT = 100, REACH = 5, SPARE = 2, CLICKS = 4;
    /** Le serveur ignore, sans le dire, une clé demandée moins de 250 ms après la précédente (PacketRate.acao de ZenkaiExtra). */
    private static final long PACE_MS = 600;
    /** Demande restée sans effet : refaite une seule fois, après ce nombre de ticks. */
    private static final int AGAIN = 60;

    /** Une clé de /keyforge. */
    record Recipe(String id, String name, ItemStack icon, boolean locked, String why, List<ForgeLogic.Need> needs, List<String> labels) {}

    /** Coffre à portée : où cliquer, et ce qu'il contenait à sa dernière ouverture. */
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
    /** Heure de notre demande à /keyforge, 0 si aucune. */
    private static long asked;
    /** Dernière clé demandée : la page que le serveur renvoie après ne doit pas couvrir le menu de vente. */
    private static long sentAt;

    private static boolean running;
    private static LocalPlayer owner;
    private static State state = State.SCAN;
    private static List<Store> stores = new ArrayList<>();
    private static final List<Recipe> todo = new ArrayList<>();
    private static Recipe recipe;
    private static int at, ticks, left, batch, made, unread, before, retries;
    /** Coffre demandé, puis son menu tenu hors de l'écran. */
    private static Store opening;
    private static AbstractContainerMenu menu;
    /** Inventaire juste avant la fabrication : ce qui apparaît ensuite est la clé. */
    private static List<ItemStack> held = List.of();
    private static final Map<ItemStack, Integer> keys = new java.util.LinkedHashMap<>();
    private static final Map<ItemStack, String> kinds = new HashMap<>();
    private static String status = "";

    static boolean running() {
        return running;
    }

    static String status() {
        return status;
    }

    static List<Recipe> recipes() {
        return recipes;
    }

    static boolean waiting() {
        return asked > 0 && System.currentTimeMillis() - asked < 5000;
    }

    // ------------------------------------------------------------------ recettes du serveur

    static void ask() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || waiting()) return;
        asked = System.currentTimeMillis();
        player.connection.sendCommand("keyforge");
    }

    /** Vrai si la page du serveur doit rester fermée : la demande vient de nous. */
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
                found.add(new Recipe((String) Reflect.call(entry, "id"), ChatLogic.plain((String) Reflect.call(entry, "name")), icon((String) Reflect.call(entry, "icon")),
                        (boolean) Reflect.call(entry, "locked"), ChatLogic.plain((String) Reflect.call(entry, "lockText")), needs, labels));
            }
            recipes = found;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Unreadable /keyforge answer", e);
            stop(L.t("Stopped: /keyforge changed", "Arrêt : /keyforge a changé"));
            asked = 0;
            return false;
        }
        boolean ours = running || System.currentTimeMillis() - sentAt < 5000 || waiting() && Minecraft.getInstance().screen instanceof KeyForgeScreen;
        asked = 0;
        return ours;
    }

    private static String full(String item) {
        return item.contains(":") ? item : "minecraft:" + item;
    }

    /** « objet#modèle », comme les icônes des boutiques du serveur. */
    private static ItemStack icon(String text) {
        int hash = text.indexOf('#');
        ItemStack stack = Ui.icon(full(hash < 0 ? text : text.substring(0, hash)));
        if (stack.isEmpty()) return new ItemStack(Items.TRIPWIRE_HOOK);
        if (hash > 0) try {
            stack.getOrCreateTag().putInt("CustomModelData", Integer.parseInt(text.substring(hash + 1)));
        } catch (NumberFormatException ignored) {
            // Une icône sans modèle reste lisible.
        }
        return stack;
    }

    private static boolean ready() {
        if (send != null) return true;
        try {
            forge = Class.forName(EXTRA + "common.zenkai.net.ForgeKeyC2S").getConstructor(String.class);
            Method found = Class.forName(EXTRA + "common.zenkai.net.ZenkaiNet").getMethod("sendToServer", Object.class);
            Map<String, String> pairs = new HashMap<>();
            ((Map<?, ?>) Reflect.field(Class.forName(EXTRA + "client.zenkai.gui.KeyForgeScreen"), "BLOCKS").get(null)).forEach((a, b) -> pairs.put((String) a, (String) b));
            blocks = pairs;
            send = found;
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("ZenkaiExtra key forge not found", e);
            return false;
        }
    }

    // ------------------------------------------------------------------ marche et arrêt

    static void start() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (running || player == null || mc.level == null) return;
        Settings s = Settings.get();
        todo.clear();
        for (Recipe r : recipes) if (s.keyForge.contains(r.id) && !r.locked) todo.add(r);
        made = 0;
        String why = todo.isEmpty() ? L.t("Choose at least one key", "Choisis au moins une clé")
                : !ready() ? L.t("ZenkaiExtra changed: keys cannot be made", "ZenkaiExtra a changé : impossible de fabriquer des clés")
                : Busy.now(mc) || player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()
                ? L.t("Not now: fight, travel or another task", "Pas maintenant : combat, voyage ou autre tâche") : "";
        if (why.isEmpty() && s.keySell) for (Recipe r : todo) if (s.keyPrices.get(r.id) == null) why = L.t("Set the price of: %s", "Règle le prix de : %s").formatted(r.name);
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
        left = s.keyMost > 0 ? s.keyMost : 640;
        state = State.SCAN;
        running = true;
        status = L.t("Reading the chests: %s/%s", "Lecture des coffres : %s/%s").formatted(0, stores.size());
    }

    static void stop(String why) {
        if (!running) return;
        running = false;
        close();
        opening = null;
        status = why + " (" + L.t("Keys made: %s", "Clés fabriquées : %s").formatted(made) + ")";
        if (owner != null) owner.displayClientMessage(Ui.text("[Zenkai] " + status), false);
    }

    /** Fin normale : les clés faites partent en vente, une par une, par le menu de vente habituel. */
    private static void finish(String why) {
        stop(why);
        List<SellRules.Rule> plan = new ArrayList<>();
        if (Settings.get().keySell) keys.forEach((key, count) -> {
            Long price = Settings.get().keyPrices.get(kinds.get(key));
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

    static void tick() {
        if (!running) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != owner || mc.level == null || mc.gameMode == null) {
            running = false;
            menu = null;
            status = L.t("Stopped: disconnected", "Arrêt : déconnexion");
            return;
        }
        if (!(mc.screen instanceof KeyForgeScreen)) {
            stop(L.t("Stopped: menu closed", "Arrêt : menu fermé"));
            return;
        }
        if (owner.isDeadOrDying() || owner.isSpectator() || FightAlert.fighting() || owner.containerMenu != (menu == null ? owner.inventoryMenu : menu)
                || !owner.containerMenu.getCarried().isEmpty()) {
            stop(L.t("Stopped: inventory unavailable", "Arrêt : inventaire indisponible"));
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

    // ------------------------------------------------------------------ coffres

    /** Coffres, tonneaux et shulkers que le joueur peut toucher et voir d'ici, comme à la souris. */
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
            if (Settings.get().keyMine && !ChestBook.counts(mc.level, pos) && (twin == null || !ChestBook.counts(mc.level, twin))) continue;
            BlockHitResult hit = seen(mc, pos);
            if (hit != null) found.add(new Store(hit, size));
        }
        return found;
    }

    private static final double[][] POINTS = {{0.5, 0.5, 0.5}, {0.5, 0.85, 0.5}, {0.5, 0.15, 0.5}, {0.1, 0.5, 0.5}, {0.9, 0.5, 0.5}, {0.5, 0.5, 0.1}, {0.5, 0.5, 0.9}};

    private static BlockHitResult seen(Minecraft mc, BlockPos pos) {
        Vec3 eyes = owner.getEyePosition();
        double reach = mc.gameMode.getPickRange();
        for (double[] p : POINTS) {
            Vec3 aim = new Vec3(pos.getX() + p[0], pos.getY() + p[1], pos.getZ() + p[2]), way = aim.subtract(eyes).normalize();
            BlockHitResult hit = mc.level.clip(new ClipContext(eyes, eyes.add(way.scale(reach)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, owner));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) return hit;
        }
        return null;
    }

    /** Vrai quand le coffre est ouvert et son contenu arrivé ; -1 dans ticks quand il ne répond pas. */
    private static boolean open(Minecraft mc, Store store) {
        if (opening != store) {
            if (!safeHand()) {
                stop(L.t("Stopped: a key in your hand could be used on a chest", "Arrêt : la clé dans ta main pourrait être utilisée sur un coffre"));
                return false;
            }
            opening = store;
            menu = null;
            ticks = 0;
            mc.gameMode.useItemOn(owner, InteractionHand.MAIN_HAND, store.hit);
            return false;
        }
        // 0 : le serveur n'a pas encore envoyé le contenu.
        if (menu != null && menu.getStateId() != 0) return true;
        ticks++;
        return false;
    }

    /** Certains coffres du serveur s'ouvrent avec une clé : elle ne doit jamais être en main. */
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
                && stack.getHoverName().getString().toLowerCase(java.util.Locale.ROOT).matches(".*\\bkey\\b.*");
    }

    /** Le coffre demandé reste hors de l'écran. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onOpen(ScreenEvent.Opening event) {
        if (!running || opening == null || menu != null || !(event.getNewScreen() instanceof AbstractContainerScreen<?> screen)) return;
        AbstractContainerMenu opened = screen.getMenu();
        // Un menu du serveur (caisse, boutique) n'a pas la taille du coffre : il s'affiche, et tout s'arrête.
        if (owner.containerMenu != opened || !(opened instanceof ChestMenu) && !(opened instanceof ShulkerBoxMenu) || opened.slots.size() - STORAGE != opening.size) return;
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
        // Un objet renommé ou marqué n'est pas un matériau.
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
        status = L.t("Reading the chests: %s/%s", "Lecture des coffres : %s/%s").formatted(at + 1, stores.size());
        Store store = stores.get(at);
        if (open(mc, store)) {
            read(store);
            close();
            at++;
        } else if (running && ticks > WAIT) {
            // Protégé ou trop lent : laissé de côté.
            unread++;
            close();
            stores.remove(at);
        }
    }

    // ------------------------------------------------------------------ fabrication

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

    /** Cases libres, sans compter la première si elle est réservée. */
    private static int free() {
        int free = 0;
        for (int i = FirstSlot.reserved() ? 1 : 0; i < STORAGE; i++) if (owner.getInventory().getItem(i).isEmpty()) free++;
        return free;
    }

    /** Choisit la clé suivante et combien en faire avant de retourner aux coffres. */
    private static void plan() {
        if (left <= 0) {
            finish(L.t("Done", "Terminé"));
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
                    finish(L.t("Stopped: inventory full", "Arrêt : inventaire plein"));
                    return;
                }
                batch = ready > 0 ? ready : ForgeLogic.batch(recipe.needs, blocks, free() - SPARE, possible);
                state = ready > 0 ? State.FORGE : State.TAKE;
                at = ticks = 0;
                return;
            }
            ForgeLogic.Need need = ForgeLogic.missing(recipe.needs, stock);
            if (need != null) for (int i = 0; i < recipe.needs.size(); i++) if (recipe.needs.get(i).item().equals(need.item())) {
                lack = L.t("Missing for %s: %s %s", "Il manque pour %s : %s %s").formatted(recipe.name, need.count(), recipe.labels.get(i));
            }
            todo.remove(0);
        }
        finish(unread > 0 && !lack.isEmpty() ? lack + ". " + L.t("Chests that did not open: %s", "Coffres qui ne se sont pas ouverts : %s").formatted(unread)
                : lack.isEmpty() ? L.t("Done", "Terminé") : lack);
    }

    private static boolean useful(Store store) {
        Map<String, Integer> have = mine(recipe);
        for (String item : store.items.keySet()) if (lack(have, item) > 0) return true;
        return false;
    }

    /** Unités qui manquent encore pour le lot, pour l'ingrédient que cet objet remplit. */
    private static int lack(Map<String, Integer> have, String item) {
        String need = ForgeLogic.serves(item, recipe.needs, blocks);
        if (need == null) return 0;
        for (ForgeLogic.Need n : recipe.needs) if (n.item().equals(need)) return n.count() * batch - have.getOrDefault(need, 0);
        return 0;
    }

    private static void take(Minecraft mc) {
        status = L.t("Taking materials: %s", "Prise des matériaux : %s").formatted(recipe.name);
        while (opening == null && at < stores.size() && !useful(stores.get(at))) at++;
        if (at >= stores.size()) {
            // Le contenu a pu changer depuis la lecture : on refait le compte une fois, avec ce qui reste vraiment.
            if (ForgeLogic.possible(recipe.needs, mine(recipe), 1) == 0) {
                if (free() <= SPARE) finish(L.t("Stopped: inventory full", "Arrêt : inventaire plein"));
                else if (++retries > 2) stop(L.t("Stopped: the chests changed", "Arrêt : les coffres ont changé"));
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

    /** Prend un stack utile, les blocs d'abord : ils tiennent moins de place. */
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
            // Dans un coffre, les 27 cases du joueur viennent d'abord, puis sa barre.
            for (int i = store.size; i < store.size + STORAGE && !menu.getCarried().isEmpty(); i++) {
                if (i == store.size + 27 && FirstSlot.reserved()) continue;
                ItemStack stack = menu.getSlot(i).getItem();
                if (pass == 0 ? ItemStack.isSameItemSameTags(stack, wanted) && stack.getCount() < stack.getMaxStackSize() : stack.isEmpty()) click(i);
            }
        }
        if (!menu.getCarried().isEmpty()) click(best);
        return true;
    }

    private static void click(int slot) {
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, ClickType.PICKUP, owner);
    }

    /** Matériaux de la clé dans l'inventaire, en unités. */
    private static int total() {
        return mine(recipe).values().stream().mapToInt(n -> n).sum();
    }

    private static void forge() {
        if (left <= 0 || ForgeLogic.possible(recipe.needs, mine(recipe), 1) == 0) {
            state = State.PLAN;
            return;
        }
        if (free() < 1) {
            finish(L.t("Stopped: inventory full", "Arrêt : inventaire plein"));
            return;
        }
        if (System.currentTimeMillis() - sentAt < PACE_MS) return;
        held = new ArrayList<>();
        for (int i = 0; i < STORAGE; i++) held.add(owner.getInventory().getItem(i).copy());
        before = total();
        if (!request()) return;
        ticks = 0;
        state = State.MADE;
        status = L.t("Making: %s", "Fabrication : %s").formatted(recipe.name) + " (" + made + ")";
    }

    private static boolean request() {
        try {
            send.invoke(null, forge.newInstance(recipe.id));
            sentAt = System.currentTimeMillis();
            return true;
        } catch (ReflectiveOperationException e) {
            stop(L.t("Stopped: /keyforge changed", "Arrêt : /keyforge a changé"));
            return false;
        }
    }

    private static int count(List<ItemStack> list, ItemStack like) {
        int count = 0;
        for (ItemStack stack : list) if (ItemStack.isSameItemSameTags(stack, like)) count += stack.getCount();
        return count;
    }

    /** La clé est faite quand les matériaux sont partis et qu'un objet nouveau est arrivé. */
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
            else if (ticks > WAIT + AGAIN) stop(L.t("Stopped: the server did not make the key", "Arrêt : le serveur n'a pas fait la clé"));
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

    /** Bouton sur la page /keyforge du serveur, dans un coin vide. Elle ne dessine pas les boutons ajoutés : on le fait nous-mêmes. */
    private static Market.Button button;

    private static boolean page(net.minecraft.client.gui.screens.Screen screen) {
        return screen.getClass().getName().equals(EXTRA + "client.zenkai.gui.KeyForgeScreen");
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!page(event.getScreen())) return;
        button = new Market.Button(event.getScreen().width - 90, event.getScreen().height - 22, 84, 16, () -> "Keycraft",
                () -> Minecraft.getInstance().setScreen(new KeyForgeScreen())).icon("minecraft:tripwire_hook").tip(L.t(
                "Makes the keys by itself with the materials of nearby chests. Added by %s.",
                "Fabrique les clés tout seul avec les matériaux des coffres proches. Ajouté par %s.").formatted(ZenkaiSMPUtilities.NAME));
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (button != null && page(event.getScreen())) button.render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (button != null && page(event.getScreen()) && button.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton())) event.setCanceled(true);
    }
}
