package fr.zenkaismputilities.item;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForge;
import fr.zenkaismputilities.craft.SmeltEngine;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.market.VaultSale;
import fr.zenkaismputilities.travel.MoneyTrip;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Vaults filled or emptied without opening them by hand. Store: the items chosen by the player go into their vaults, from the first to
 * the last. Empty: a vault goes into the open chest, through the inventory. Errand: another feature chooses what comes out. The mod writes /vault, clicks the vault in the server menu
 * and moves the stacks with normal clicks. At the slightest doubt, it stops: nothing is ever thrown away.
 */
public final class VaultRun {
    private VaultRun() {}

    private enum State { SEND, MENU, PICK, VAULT, MOVE, CLOSE, CHEST, FILL }

    /** Another feature that needs items from the vaults. */
    public interface Errand {
        /** Place in this vault of the next stack to take out, or -1. */
        int pick(List<ItemStack> vault);

        /** False as soon as the player gave up. */
        boolean goes();
    }

    public static final ItemList LIST = new ItemList("vault", false);
    static final int[] STACKS = {0, 1, 3, 6, 9, 18, 27};
    private static final int INVENTORY = 36, HOTBAR = 9, SEND_WAIT = 12;
    /** After the player got in the way, and time during which a requested menu may still arrive. */
    private static final long PAUSE_MS = 3000, LATE_MS = 5000, HALT_MS = 60_000, REST_MS = 5000;

    /** Started by the button: everything is told to the player. */
    private static boolean running, pour, asked;
    private static State state = State.SEND;
    private static LocalPlayer owner;
    private static AbstractContainerMenu menu;
    /** Chest screen kept off screen: given back to the player at the end. */
    private static Screen hidden;
    private static int ticks, wait, vault, moved, failed, room, tries;
    private static long later, late, ended;
    /** Failed runs in a row: the wait gets longer, and the chat only says it once. */
    private static int streak;
    /** Vaults full during this run, and those the server does not open: forgotten at the next connection. */
    private static final Set<Integer> FULL = new HashSet<>(), SHUT = new HashSet<>();
    private static LocalPlayer knownBy;
    /** Vaults of the player, read in /vault; empty until then. */
    static final Set<Integer> OWNED = new TreeSet<>();
    /** Destinations without room at the last run (0: any vault): only their stacks wait before the next attempt. */
    private static final Set<Integer> BLOCKED = new HashSet<>();
    /** Inventory slots filled from the vault. */
    private static final List<Integer> CARRIED = new ArrayList<>();
    private static BlockHitResult chest;
    private static boolean emptied;
    private static Errand errand;
    /** The last errand reached its end, and the inventory was full before the last vault. */
    private static boolean fetched, packed;

    public static boolean running() {
        return running;
    }

    /** Wait before trusting a slot: the game guesses the result of a click before the server's answer. */
    private static int lag() {
        var info = owner.connection.getPlayerInfo(owner.getUUID());
        return 6 + (info == null ? 0 : Math.min(1000, Math.max(0, info.getLatency())) / 25);
    }

    // ------------------------------------------------------------------ start

    /** Stacks of the list this run may take. */
    private static List<Integer> matching(LocalPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < INVENTORY; i++) {
            ItemStack stack = player.getInventory().items.get(i);
            if (DropLogic.allowed(i, player.getInventory().selected, Settings.get().item.vaultBar) && !stack.isEmpty()
                    && LIST.find(stack) != null
                    && !Favorites.has(stack)) slots.add(i);
        }
        return slots;
    }

    /** Vault chosen for the stack of this slot, 0 for any. */
    private static int want(LocalPlayer player, int slot) {
        ItemList.Rule rule = LIST.find(player.getInventory().items.get(slot));
        return rule == null ? 0 : rule.vault;
    }

    private static Set<Integer> wants(LocalPlayer player) {
        Set<Integer> wants = new TreeSet<>();
        for (int slot : matching(player)) wants.add(want(player, slot));
        return wants;
    }

    /** Enough for a new run? After a failure for lack of room, the stacks that go elsewhere do not wait. */
    private static boolean ready(LocalPlayer player) {
        List<Integer> slots = matching(player);
        if (System.currentTimeMillis() < later) slots.removeIf(slot -> BLOCKED.isEmpty() || BLOCKED.contains(want(player, slot)));
        List<ItemStack> kinds = new ArrayList<>();
        for (int slot : slots) {
            ItemStack stack = player.getInventory().items.get(slot);
            ItemStack same = kinds.stream().filter(kind -> ItemStack.isSameItemSameTags(kind, stack)).findFirst().orElse(null);
            if (same == null) kinds.add(stack.copy());
            else same.grow(stack.getCount());
        }
        int whole = 0;
        for (ItemStack kind : kinds) whole += kind.getCount() / kind.getMaxStackSize();
        return VaultLogic.enough(Settings.get().item.vaultStacks, slots.size(), whole, spare(player).isEmpty());
    }

    static int waiting() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null || LIST.get().isEmpty() ? 0 : matching(player).size();
    }

    private static boolean free(LocalPlayer player) {
        return !running && player != null && !player.isSpectator() && !player.isCreative() && !player.isDeadOrDying()
                && player.inventoryMenu.getCarried().isEmpty()
                && !SellEngine.running() && !SmeltEngine.running() && !BlockEngine.running() && !KeyForge.running()
                && MoneyTrip.idle() && Busy.settled();
    }

    private static void automatic(Minecraft mc) {
        Settings s = Settings.get();
        LocalPlayer player = mc.player;
        if (knownBy != player) {
            knownBy = player;
            SHUT.clear();
            BLOCKED.clear();
            OWNED.clear();
            later = streak = 0;
        }
        if (!s.item.vaultOn || ++ticks % 20 != 0 || VaultSale.running() || LIST.get().isEmpty() || !free(player) || taken(mc)
                || player.containerMenu != player.inventoryMenu
                || System.currentTimeMillis() - ended < REST_MS || !ready(player)) return;
        store();
    }

    /** Inventory or chest in front of the player: it goes first. The chat and all other menus are not in the way. */
    private static boolean taken(Minecraft mc) {
        return mc.screen instanceof AbstractContainerScreen;
    }

    /** A chest opened or closed behind the scenes by the server must not close the player's menu or chat (LocalPlayerMixin). */
    public static boolean keepsScreen(Screen screen) {
        return screen != null && !(screen instanceof AbstractContainerScreen)
                && (Popup.chatting(screen) || screen instanceof Popup || running || System.currentTimeMillis() < late);
    }

    /** Stores now, without waiting for the number of stacks. */
    static void now() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (free(player) && player.containerMenu == player.inventoryMenu && !matching(player).isEmpty()) {
            store();
            asked = true;
        }
    }

    public static boolean fetched() {
        return fetched;
    }

    public static boolean packed() {
        return packed;
    }

    /** Last vault opened. */
    public static int vault() {
        return vault;
    }

    /** Opens the vaults one by one from this number, and takes out what the errand picks. False: not now. */
    public static boolean fetch(Errand wanted, int from) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!free(player) || player.containerMenu != player.inventoryMenu || spare(player).size() < 2) return false;
        store();
        errand = wanted;
        asked = true;
        vault = from - 1;
        return true;
    }

    private static void store() {
        begin();
        pour = false;
    }

    private static void begin() {
        owner = Minecraft.getInstance().player;
        running = true;
        asked = false;
        state = State.SEND;
        menu = null;
        hidden = null;
        wait = vault = moved = failed = tries = 0;
        emptied = fetched = packed = false;
        errand = null;
        FULL.clear();
        BLOCKED.clear();
        CARRIED.clear();
    }

    private static void pour(int number, AbstractContainerScreen<?> screen) {
        LocalPlayer player = Minecraft.getInstance().player;
        BlockHitResult hit = ChestBook.hit();
        if (!free(player) || hit == null || player.containerMenu != screen.getMenu() || !screen.getMenu().getCarried().isEmpty()) return;
        int empty = empties(screen.getMenu());
        if (empty == 0 || spare(player).isEmpty()) {
            say(empty == 0 ? L.t("This chest is full.") : L.t("Your inventory needs at least one free slot."));
            return;
        }
        ChestSort.stop();
        begin();
        pour = true;
        vault = number;
        chest = hit;
        room = empty;
        player.closeContainer();
    }

    private static int empties(AbstractContainerMenu open) {
        int empty = 0;
        for (int i = 0; i < open.slots.size() - INVENTORY; i++) if (open.getSlot(i).getItem().isEmpty()) empty++;
        return empty;
    }

    /** Free inventory slots, without the first one when the player keeps it empty. */
    private static List<Integer> spare(LocalPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (int i = FirstSlot.reserved() ? 1 : 0; i < INVENTORY; i++) if (player.getInventory().items.get(i).isEmpty()) slots.add(i);
        return slots;
    }

    // ------------------------------------------------------------------ end

    private static void say(String text) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Ui.text("[Zenkai] " + text), false);
    }

    public static void stop(String why) {
        if (!running) return;
        running = false;
        long now = System.currentTimeMillis();
        ended = now;
        waitsMenu(now);
        streak = moved > 0 && failed == 0 ? 0 : streak + 1;
        // A vault too slow to open gets another chance at the next attempt.
        if (failed > 0) SHUT.clear();
        later = now + VaultLogic.retry(streak);
        if (!pour && !asked && streak > 1) why = null;
        Minecraft mc = Minecraft.getInstance();
        boolean same = mc.player == owner;
        if (same && pour && state == State.FILL && hidden != null && menu != null && owner.containerMenu == menu && mc.screen == null) {
            // The filled chest is shown: it is the one the player was looking at.
            Screen show = hidden;
            menu = null;
            hidden = null;
            mc.setScreen(show);
        } else close();
        if (same && why != null && !why.isEmpty()) say(why);
        else if (same && why != null) mc.gui.setOverlayMessage(Ui.text(done()), false);
    }

    /** STOP button: one minute of rest, then the automatic storage resumes by itself. */
    static void halt() {
        stop(L.t("Stopped"));
        BLOCKED.clear();
        later = System.currentTimeMillis() + HALT_MS;
    }

    private static void waitsMenu(long now) {
        if (menu == null && (state == State.MENU || state == State.VAULT || state == State.CHEST)) late = now + LATE_MS;
    }

    /** The player opens something else. The automatic storage steps aside silently and resumes as soon as possible. */
    private static void aside() {
        if (pour || asked) {
            failed++;
            stop(L.t("Vaults: stopped, another menu opened."));
            return;
        }
        long now = System.currentTimeMillis();
        waitsMenu(now);
        running = false;
        later = now + PAUSE_MS;
        close();
    }

    private static String done() {
        return pour ? L.t("Vault #%s: %s stacks moved to the chest").formatted(vault, moved)
                : L.t("Stored in your vaults: %s stacks").formatted(moved);
    }

    private static void close() {
        if (menu != null && Minecraft.getInstance().player == owner && owner.containerMenu == menu) {
            owner.connection.send(new ServerboundContainerClosePacket(menu.containerId));
            owner.containerMenu = owner.inventoryMenu;
        }
        menu = null;
        hidden = null;
    }

    private static void next(State to, int delay) {
        state = to;
        wait = delay;
        ticks = 0;
    }

    // ------------------------------------------------------------------ steps

    /** An unexpected error never turns the storage off: it starts again after a wait, silently. */
    public static void tick(Minecraft mc) {
        try {
            step(mc);
        } catch (RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Vaults: this run failed, it will try again", e);
            running = false;
            menu = null;
            hidden = null;
            later = System.currentTimeMillis() + VaultLogic.retry(++streak);
            if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu && !taken(mc)) {
                mc.player.connection.send(new ServerboundContainerClosePacket(mc.player.containerMenu.containerId));
                mc.player.containerMenu = mc.player.inventoryMenu;
            }
        }
    }

    private static void step(Minecraft mc) {
        if (!running) {
            // The body of another lobby would keep its whole world in memory.
            if (mc.player != owner) owner = null;
            automatic(mc);
            return;
        }
        if (mc.player != owner || mc.gameMode == null || owner.isDeadOrDying()) {
            running = false;
            menu = null;
            hidden = null;
            return;
        }
        if (taken(mc) || SellEngine.running() || menu != null && owner.containerMenu != menu) {
            aside();
            return;
        }
        if (errand != null && !errand.goes()) {
            stop(L.t("Stopped: menu closed"));
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        ticks++;
        advance(mc, 60 + lag());
    }

    /** patience: ticks given to the server to open what was asked. */
    private static void advance(Minecraft mc, int patience) {
        switch (state) {
            case SEND -> {
                if (owner.containerMenu != owner.inventoryMenu) return;
                next(State.MENU, 0);
                owner.connection.sendCommand("vault");
            }
            case MENU -> {
                if (menu != null && menu.getStateId() != 0) next(State.PICK, 1);
                else if (ticks > patience) {
                    failed++;
                    stop(L.t("Vaults: the server did not open /vault."));
                }
            }
            case PICK -> pick(mc);
            case VAULT -> {
                if (menu != null && menu.getStateId() != 0) {
                    tries = 0;
                    next(State.MOVE, 1);
                } else if (ticks > patience) shut();
            }
            case MOVE -> {
                if (pour) take(mc);
                else if (errand != null) fetch(mc);
                else put(mc);
            }
            case CLOSE -> {
                close();
                if (pour) next(State.CHEST, 4);
                else if (errand != null && packed) ready();
                else if (errand == null && matching(owner).isEmpty()) stop("");
                else next(State.SEND, SEND_WAIT);
            }
            case CHEST -> chest(mc, patience);
            case FILL -> fill(mc);
        }
    }

    /** This vault did not open: not unlocked, its menu stays open or the server closed it. */
    private static void shut() {
        SHUT.add(vault);
        if (pour) {
            failed++;
            stop(L.t("Vault #%s did not open.").formatted(vault));
            return;
        }
        if (owner.containerMenu != owner.inventoryMenu) {
            menu = owner.containerMenu;
            close();
        }
        next(State.SEND, SEND_WAIT);
    }

    /** The chest of the player is opened again, twice at most. */
    private static void chest(Minecraft mc, int patience) {
        if (menu != null && menu.getStateId() != 0) next(State.FILL, 1);
        else if (menu == null && (ticks == 1 || ticks == 1 + patience / 2)) {
            if (owner.getEyePosition().distanceTo(chest.getLocation()) > 5 || owner.isShiftKeyDown()) lost();
            else mc.gameMode.useItemOn(owner, InteractionHand.MAIN_HAND, chest);
        } else if (ticks > patience) lost();
    }

    /** The errand is over: its owner goes on. */
    private static void ready() {
        fetched = true;
        stop(null);
    }

    private static void lost() {
        failed++;
        stop(L.t("Vaults: the chest cannot be opened any more. What was taken out is in your inventory."));
    }

    /** The right vault in the server menu: its number is written on it. */
    private static void pick(Minecraft mc) {
        TreeMap<Integer, Integer> slots = new TreeMap<>();
        for (int i = 0; i < menu.slots.size() - INVENTORY; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            int number = stack.isEmpty() ? 0 : VaultLogic.number(stack.getHoverName().getString());
            if (number == 0) continue;
            boolean locked = false;
            for (var line : stack.getTooltipLines(owner, TooltipFlag.NORMAL)) locked |= VaultLogic.locked(line.getString());
            if (!locked) slots.putIfAbsent(number, i);
        }
        if (slots.isEmpty()) {
            failed++;
            stop(L.t("Vaults: the /vault menu could not be read."));
            return;
        }
        OWNED.clear();
        OWNED.addAll(slots.keySet());
        if (pour && !slots.containsKey(vault)) {
            failed++;
            stop(L.t("You don't have vault #%s.").formatted(vault));
            return;
        }
        if (errand != null) {
            vault = VaultLogic.after(OWNED, vault, Settings.get().item.vaultSkip);
            if (vault == 0) {
                ready();
                return;
            }
        } else if (!pour) {
            Set<Integer> closed = new HashSet<>(FULL), wants = wants(owner);
            closed.addAll(SHUT);
            vault = VaultLogic.first(slots.keySet(), closed, Settings.get().item.vaultSkip, wants);
            if (vault == 0) {
                failed++;
                BLOCKED.addAll(wants);
                int only = wants.size() == 1 ? wants.iterator().next() : 0, left = matching(owner).size();
                stop(only > 0 ? L.t("Vault #%s has no room or is not yours: %s stacks stay with you. It will try again by itself.")
                        .formatted(only, left)
                        : L.t("Your vaults are full: %s stacks stored, %s left. It will try again by itself.").formatted(moved, left));
                return;
            }
        }
        int slot = slots.get(vault), id = menu.containerId;
        // The vault replaces this menu: the next screen is its own.
        menu = null;
        next(State.VAULT, 0);
        mc.gameMode.handleInventoryMouseClick(id, slot, 0, ClickType.PICKUP, owner);
    }

    /** Inventory slot in a chest menu: the hotbar is the last row there. */
    private static int inMenu(int slot) {
        return menu.slots.size() - INVENTORY + (slot < HOTBAR ? INVENTORY - HOTBAR + slot : slot - HOTBAR);
    }

    private static void put(Minecraft mc) {
        List<Integer> slots = matching(owner);
        slots.removeIf(slot -> !VaultLogic.takes(vault, want(owner, slot), Settings.get().item.vaultSkip));
        if (slots.isEmpty()) {
            // Leaves the server time to give back what it would refuse.
            if (tries++ == 0) wait = lag();
            else next(State.CLOSE, 0);
            return;
        }
        if (tries > 1) {
            FULL.add(vault);
            next(State.CLOSE, 0);
            return;
        }
        int slot = slots.get(0), before = owner.getInventory().items.get(slot).getCount();
        mc.gameMode.handleInventoryMouseClick(menu.containerId, inMenu(slot), 0, ClickType.QUICK_MOVE, owner);
        ItemStack left = owner.getInventory().items.get(slot);
        if (left.isEmpty()) {
            moved++;
            wait = 1;
        } else if (left.getCount() == before || ticks > 2000) {
            FULL.add(vault);
            next(State.CLOSE, 0);
        } else wait = 1;
        // Stacks given back by the server afterwards: we do not start again endlessly.
        if (tries == 1) tries = 2;
    }

    private static void fetch(Minecraft mc) {
        List<Integer> spare = spare(owner);
        List<ItemStack> box = menu.slots.subList(0, menu.slots.size() - INVENTORY).stream().map(slot -> slot.getItem()).toList();
        int from = ticks > 2000 ? -1 : errand.pick(box);
        // One slot stays free: the sale needs it to cut the lots.
        packed = from >= 0 && spare.size() < 2;
        if (from < 0 || packed) {
            next(State.CLOSE, lag());
            return;
        }
        grab(mc, from, spare.get(0));
        moved++;
        wait = 1;
    }

    /** A whole stack, from the open vault to this precise empty slot. */
    private static void grab(Minecraft mc, int from, int to) {
        mc.gameMode.handleInventoryMouseClick(menu.containerId, from, 0, ClickType.PICKUP, owner);
        mc.gameMode.handleInventoryMouseClick(menu.containerId, inMenu(to), 0, ClickType.PICKUP, owner);
        if (!menu.getCarried().isEmpty()) mc.gameMode.handleInventoryMouseClick(menu.containerId, from, 0, ClickType.PICKUP, owner);
    }

    private static void take(Minecraft mc) {
        List<Integer> spare = spare(owner);
        int from = -1;
        for (int i = 0; i < menu.slots.size() - INVENTORY && from < 0; i++) if (!menu.getSlot(i).getItem().isEmpty()) from = i;
        if (from < 0) emptied = true;
        if (from < 0 || spare.isEmpty() || CARRIED.size() >= room) {
            if (CARRIED.isEmpty()) {
                if (from >= 0) failed++;
                stop(moved > 0 ? "" : L.t("Vault #%s is already empty.").formatted(vault));
                return;
            }
            next(State.CLOSE, lag());
            return;
        }
        int to = spare.get(0);
        // Into one precise empty slot: these stacks, and only these, will go into the chest.
        grab(mc, from, to);
        CARRIED.add(to);
        wait = 1;
    }

    private static void fill(Minecraft mc) {
        if (CARRIED.isEmpty()) {
            if (tries++ == 0) {
                wait = lag();
                return;
            }
            room = empties(menu);
            if (emptied || room == 0) {
                stop(emptied ? "" : L.t("This chest is full: %s stacks moved from vault #%s.").formatted(moved, vault));
                return;
            }
            tries = 0;
            close();
            next(State.SEND, SEND_WAIT);
            return;
        }
        int slot = CARRIED.remove(0);
        if (owner.getInventory().items.get(slot).isEmpty()) return;
        mc.gameMode.handleInventoryMouseClick(menu.containerId, inMenu(slot), 0, ClickType.QUICK_MOVE, owner);
        if (!owner.getInventory().items.get(slot).isEmpty()) {
            failed++;
            stop(L.t("This chest is full. The rest is in your inventory."));
            return;
        }
        moved++;
        wait = 1;
    }

    /** The menus we requested stay off screen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onOpen(ScreenEvent.Opening event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(event.getNewScreen() instanceof AbstractContainerScreen<?> screen)
                || player.containerMenu != screen.getMenu())
            return;
        boolean list = VaultLogic.isMenu(screen.getTitle().getString());
        boolean box = VaultLogic.numbered(screen.getTitle().getString());
        if (!running || !(state == State.MENU && list || state == State.VAULT && box || state == State.CHEST && !list)) {
            if ((list || box) && System.currentTimeMillis() < late) {
                // Requested by an interrupted run: it arrives too late, the player does not see it.
                late = 0;
                player.connection.send(new ServerboundContainerClosePacket(screen.getMenu().containerId));
                player.containerMenu = player.inventoryMenu;
                event.setCanceled(true);
            }
            return;
        }
        menu = screen.getMenu();
        if (state == State.CHEST) {
            hidden = screen;
            ChestBook.reopened(menu);
        }
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------ chest buttons

    static void buttons(ScreenEvent.Init.Post event, AbstractContainerScreen<?> screen, int x, int y, int w) {
        Settings s = Settings.get();
        String tip = L.t("Everything in this vault goes into this chest, through your inventory. Stay next to the chest. The arrows change the vault. Added by %s.").formatted(ZenkaiSMPUtilities.NAME);
        event.addListener(new Market.Button(x, y, w, 16, () -> L.t("Empty vault #%s").formatted(s.item.vaultPour),
                () -> pour(s.item.vaultPour, screen))
                .tip(tip));
        event.addListener(new Market.Button(x, y + 17, w / 2 - 1, 14, () -> "<", () -> s.item.vaultPour = Math.max(1, s.item.vaultPour - 1))
                .usable(() -> s.item.vaultPour > 1));
        event.addListener(new Market.Button(x + w / 2 + 1, y + 17, w - w / 2 - 1, 14, () -> ">",
                () -> s.item.vaultPour = Math.min(ItemSettings.MAX_VAULT, s.item.vaultPour + 1))
                .usable(() -> s.item.vaultPour < ItemSettings.MAX_VAULT));
    }
}
