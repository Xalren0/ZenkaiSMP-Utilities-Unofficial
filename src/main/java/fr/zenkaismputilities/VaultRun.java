package fr.zenkaismputilities;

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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * Vaults remplis ou vidés sans les ouvrir à la main. Ranger : les objets choisis par le joueur vont dans ses vaults, du premier au dernier.
 * Vider : un vault passe dans le coffre ouvert, par l'inventaire. Le mod écrit /vault, clique le vault dans le menu du serveur et
 * déplace les stacks avec des clics normaux. Au moindre doute, il s'arrête : rien n'est jamais jeté.
 */
public final class VaultRun {
    private VaultRun() {}

    private enum State { SEND, MENU, PICK, VAULT, MOVE, CLOSE, CHEST, FILL }

    static final ItemList LIST = new ItemList("vault", false);
    static final int[] STACKS = {1, 3, 6, 9, 18, 27};
    private static final int INVENTORY = 36, HOTBAR = 9, SEND_WAIT = 12;
    /** Après une gêne du joueur, et temps pendant lequel un menu demandé peut encore arriver. */
    private static final long PAUSE_MS = 3000, LATE_MS = 5000, HALT_MS = 60_000;

    /** Lancé par le bouton : tout est dit au joueur. */
    private static boolean running, pour, asked;
    private static State state = State.SEND;
    private static LocalPlayer owner;
    private static AbstractContainerMenu menu;
    /** Écran du coffre gardé hors de l'écran : rendu au joueur à la fin. */
    private static Screen hidden;
    private static int ticks, wait, vault, moved, failed, room, tries;
    private static long later, late;
    /** Rangements ratés de suite : l'attente s'allonge, et le chat ne le dit qu'une fois. */
    private static int streak;
    /** Vaults pleins pendant ce rangement, et ceux que le serveur n'ouvre pas : oubliés à la connexion suivante. */
    private static final Set<Integer> FULL = new HashSet<>(), SHUT = new HashSet<>();
    private static LocalPlayer knownBy;
    /** Cases de l'inventaire remplies depuis le vault. */
    private static final List<Integer> CARRIED = new ArrayList<>();
    private static BlockHitResult chest;
    private static boolean emptied;

    static boolean running() {
        return running;
    }

    /** Attente avant de croire une case : le jeu devine le résultat d'un clic avant la réponse du serveur. */
    private static int lag() {
        var info = owner.connection.getPlayerInfo(owner.getUUID());
        return 6 + (info == null ? 0 : Math.min(1000, Math.max(0, info.getLatency())) / 25);
    }

    // ------------------------------------------------------------------ départ

    /** Stacks de la liste que ce rangement peut prendre. */
    private static List<Integer> matching(LocalPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < INVENTORY; i++) {
            ItemStack stack = player.getInventory().items.get(i);
            if (DropLogic.allowed(i, player.getInventory().selected, Settings.get().vaultBar) && !stack.isEmpty() && LIST.find(stack) != null && !Favorites.has(stack)) slots.add(i);
        }
        return slots;
    }

    static int waiting() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null || LIST.get().isEmpty() ? 0 : matching(player).size();
    }

    private static boolean free(LocalPlayer player) {
        return !running && player != null && !player.isSpectator() && !player.isCreative() && !player.isDeadOrDying() && player.inventoryMenu.getCarried().isEmpty()
                && !SellEngine.running() && !SmeltEngine.running() && !BlockEngine.running() && !KeyForge.running() && MoneyTrip.idle() && Busy.settled();
    }

    private static void automatic(Minecraft mc) {
        Settings s = Settings.get();
        LocalPlayer player = mc.player;
        if (knownBy != player) {
            knownBy = player;
            SHUT.clear();
            later = streak = 0;
        }
        if (!s.vaultOn || ++ticks % 20 != 0 || LIST.get().isEmpty() || !free(player) || taken(mc) || player.containerMenu != player.inventoryMenu
                || System.currentTimeMillis() < later || matching(player).size() < s.vaultStacks) return;
        store();
    }

    /** Inventaire ou coffre sous les yeux du joueur : il passe avant. Le chat et tous les autres menus ne gênent pas. */
    private static boolean taken(Minecraft mc) {
        return mc.screen instanceof AbstractContainerScreen;
    }

    /** Un coffre ouvert ou fermé en coulisse par le serveur ne doit pas fermer le menu ou le chat du joueur (LocalPlayerMixin). */
    public static boolean keepsScreen(Screen screen) {
        return screen != null && !(screen instanceof AbstractContainerScreen) && (Popup.chatting(screen) || screen instanceof Popup || running || System.currentTimeMillis() < late);
    }

    /** Range maintenant, sans attendre le nombre de stacks. */
    static void now() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (free(player) && player.containerMenu == player.inventoryMenu && !matching(player).isEmpty()) {
            store();
            asked = true;
        }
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
        emptied = false;
        FULL.clear();
        CARRIED.clear();
    }

    private static void pour(int number, AbstractContainerScreen<?> screen) {
        LocalPlayer player = Minecraft.getInstance().player;
        BlockHitResult hit = ChestBook.hit();
        if (!free(player) || hit == null || player.containerMenu != screen.getMenu() || !screen.getMenu().getCarried().isEmpty()) return;
        int empty = empties(screen.getMenu());
        if (empty == 0 || spare(player).isEmpty()) {
            say(empty == 0 ? L.t("This chest is full.", "Ce coffre est plein.") : L.t("Your inventory needs at least one free slot.", "Il faut au moins une case libre dans ton inventaire."));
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

    /** Cases libres de l'inventaire, sans la première si le joueur la garde vide. */
    private static List<Integer> spare(LocalPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (int i = FirstSlot.reserved() ? 1 : 0; i < INVENTORY; i++) if (player.getInventory().items.get(i).isEmpty()) slots.add(i);
        return slots;
    }

    // ------------------------------------------------------------------ fin

    private static void say(String text) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Ui.text("[Zenkai] " + text), false);
    }

    static void stop(String why) {
        if (!running) return;
        running = false;
        long now = System.currentTimeMillis();
        waitsMenu(now);
        streak = moved > 0 && failed == 0 ? 0 : streak + 1;
        // Un vault trop lent à s'ouvrir a droit à une autre chance au prochain essai.
        if (failed > 0) SHUT.clear();
        later = now + VaultLogic.retry(streak);
        if (!pour && !asked && streak > 1) why = null;
        Minecraft mc = Minecraft.getInstance();
        boolean same = mc.player == owner;
        if (same && pour && state == State.FILL && hidden != null && menu != null && owner.containerMenu == menu && mc.screen == null) {
            // Le coffre rempli s'affiche : c'est lui que le joueur regardait.
            Screen show = hidden;
            menu = null;
            hidden = null;
            mc.setScreen(show);
        } else close();
        if (same && why != null && !why.isEmpty()) say(why);
        else if (same && why != null) mc.gui.setOverlayMessage(Ui.text(done()), false);
    }

    /** Bouton ARRÊTER : une minute de repos, puis le rangement automatique reprend de lui-même. */
    static void halt() {
        stop(L.t("Stopped", "Arrêté"));
        later = System.currentTimeMillis() + HALT_MS;
    }

    private static void waitsMenu(long now) {
        if (menu == null && (state == State.MENU || state == State.VAULT || state == State.CHEST)) late = now + LATE_MS;
    }

    /** Le joueur ouvre autre chose. Le rangement automatique s'efface sans rien dire et reprend dès que possible. */
    private static void aside() {
        if (pour || asked) {
            failed++;
            stop(L.t("Vaults: stopped, another menu opened.", "Vaults : arrêté, un autre menu s'est ouvert."));
            return;
        }
        long now = System.currentTimeMillis();
        waitsMenu(now);
        running = false;
        later = now + PAUSE_MS;
        close();
    }

    private static String done() {
        return pour ? L.t("Vault #%s: %s stacks moved to the chest", "Vault #%s : %s stacks mis dans le coffre").formatted(vault, moved)
                : L.t("Stored in your vaults: %s stacks", "Rangés dans tes vaults : %s stacks").formatted(moved);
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

    // ------------------------------------------------------------------ déroulé

    /** Une erreur imprévue ne coupe jamais le rangement : il repart après une attente, sans rien dire. */
    static void tick(Minecraft mc) {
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
        if (wait > 0) {
            wait--;
            return;
        }
        ticks++;
        int patience = 60 + lag();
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
                    stop(L.t("Vaults: the server did not open /vault.", "Vaults : le serveur n'a pas ouvert /vault."));
                }
            }
            case PICK -> pick(mc);
            case VAULT -> {
                if (menu != null && menu.getStateId() != 0) {
                    tries = 0;
                    next(State.MOVE, 1);
                } else if (ticks > patience) {
                    // Pas débloqué : le menu reste ouvert ou le serveur l'a fermé.
                    SHUT.add(vault);
                    if (pour) {
                        failed++;
                        stop(L.t("Vault #%s did not open.", "Le vault #%s ne s'est pas ouvert.").formatted(vault));
                        return;
                    }
                    if (owner.containerMenu != owner.inventoryMenu) {
                        menu = owner.containerMenu;
                        close();
                    }
                    next(State.SEND, SEND_WAIT);
                }
            }
            case MOVE -> {
                if (pour) take(mc);
                else put(mc);
            }
            case CLOSE -> {
                close();
                if (pour) next(State.CHEST, 4);
                else if (matching(owner).isEmpty()) stop("");
                else next(State.SEND, SEND_WAIT);
            }
            case CHEST -> {
                if (menu != null) {
                    if (menu.getStateId() != 0) next(State.FILL, 1);
                    else if (ticks > patience) lost();
                } else if (ticks == 1 || ticks == 1 + patience / 2) {
                    if (owner.getEyePosition().distanceTo(chest.getLocation()) > 5 || owner.isShiftKeyDown()) lost();
                    else mc.gameMode.useItemOn(owner, InteractionHand.MAIN_HAND, chest);
                } else if (ticks > patience) lost();
            }
            case FILL -> fill(mc);
        }
    }

    private static void lost() {
        failed++;
        stop(L.t("Vaults: the chest cannot be opened any more. What was taken out is in your inventory.",
                "Vaults : le coffre ne s'ouvre plus. Ce qui a été sorti est dans ton inventaire."));
    }

    /** Le bon vault dans le menu du serveur : son numéro est écrit dessus. */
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
            stop(L.t("Vaults: the /vault menu could not be read.", "Vaults : le menu de /vault n'a pas pu être lu."));
            return;
        }
        if (pour && !slots.containsKey(vault)) {
            failed++;
            stop(L.t("You don't have vault #%s.", "Tu n'as pas le vault #%s.").formatted(vault));
            return;
        }
        if (!pour) {
            slots.keySet().removeIf(number -> FULL.contains(number) || SHUT.contains(number));
            if (slots.isEmpty()) {
                failed++;
                stop(L.t("Your vaults are full: %s stacks stored, %s left. It will try again by itself.", "Tes vaults sont pleins : %s stacks rangés, %s restants. Il réessaiera tout seul.")
                        .formatted(moved, matching(owner).size()));
                return;
            }
            vault = slots.firstKey();
        }
        int slot = slots.get(vault), id = menu.containerId;
        // Le vault remplace ce menu : l'écran suivant est le sien.
        menu = null;
        next(State.VAULT, 0);
        mc.gameMode.handleInventoryMouseClick(id, slot, 0, ClickType.PICKUP, owner);
    }

    /** Case de l'inventaire dans un menu de coffre : la barre 1-9 y est la dernière ligne. */
    private static int inMenu(int slot) {
        return menu.slots.size() - INVENTORY + (slot < HOTBAR ? INVENTORY - HOTBAR + slot : slot - HOTBAR);
    }

    private static void put(Minecraft mc) {
        List<Integer> slots = matching(owner);
        if (slots.isEmpty()) {
            // Laisse au serveur le temps de rendre ce qu'il refuserait.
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
        // Stacks rendus par le serveur après coup : on ne recommence pas sans fin.
        if (tries == 1) tries = 2;
    }

    private static void take(Minecraft mc) {
        List<Integer> spare = spare(owner);
        int from = -1;
        for (int i = 0; i < menu.slots.size() - INVENTORY && from < 0; i++) if (!menu.getSlot(i).getItem().isEmpty()) from = i;
        if (from < 0) emptied = true;
        if (from < 0 || spare.isEmpty() || CARRIED.size() >= room) {
            if (CARRIED.isEmpty()) {
                if (from >= 0) failed++;
                stop(moved > 0 ? "" : L.t("Vault #%s is already empty.", "Le vault #%s est déjà vide.").formatted(vault));
                return;
            }
            next(State.CLOSE, lag());
            return;
        }
        int to = spare.get(0);
        // Dans une case vide précise : ces stacks, et eux seuls, iront dans le coffre.
        mc.gameMode.handleInventoryMouseClick(menu.containerId, from, 0, ClickType.PICKUP, owner);
        mc.gameMode.handleInventoryMouseClick(menu.containerId, inMenu(to), 0, ClickType.PICKUP, owner);
        if (!menu.getCarried().isEmpty()) mc.gameMode.handleInventoryMouseClick(menu.containerId, from, 0, ClickType.PICKUP, owner);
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
                stop(emptied ? "" : L.t("This chest is full: %s stacks moved from vault #%s.", "Ce coffre est plein : %s stacks sortis du vault #%s.").formatted(moved, vault));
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
            stop(L.t("This chest is full. The rest is in your inventory.", "Ce coffre est plein. Le reste est dans ton inventaire."));
            return;
        }
        moved++;
        wait = 1;
    }

    /** Les menus que nous avons demandés restent hors de l'écran. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onOpen(ScreenEvent.Opening event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(event.getNewScreen() instanceof AbstractContainerScreen<?> screen) || player.containerMenu != screen.getMenu()) return;
        boolean list = VaultLogic.isMenu(screen.getTitle().getString());
        boolean box = VaultLogic.numbered(screen.getTitle().getString());
        if (!running || !(state == State.MENU && list || state == State.VAULT && box || state == State.CHEST && !list)) {
            if ((list || box) && System.currentTimeMillis() < late) {
                // Demandé par un rangement interrompu : il arrive trop tard, le joueur ne le voit pas.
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

    // ------------------------------------------------------------------ boutons du coffre

    static void buttons(ScreenEvent.Init.Post event, AbstractContainerScreen<?> screen, int x, int y, int w) {
        Settings s = Settings.get();
        String tip = L.t("Everything in this vault goes into this chest, through your inventory. Stay next to the chest. The arrows change the vault. Added by %s.",
                "Tout ce vault passe dans ce coffre, par ton inventaire. Reste à côté du coffre. Les flèches changent de vault. Ajouté par %s.").formatted(ZenkaiSMPUtilities.NAME);
        event.addListener(new Market.Button(x, y, w, 16, () -> L.t("Empty vault #%s", "Vider vault #%s").formatted(s.vaultPour), () -> pour(s.vaultPour, screen)).tip(tip));
        event.addListener(new Market.Button(x, y + 17, w / 2 - 1, 14, () -> "<", () -> s.vaultPour = Math.max(1, s.vaultPour - 1)).usable(() -> s.vaultPour > 1));
        event.addListener(new Market.Button(x + w / 2 + 1, y + 17, w - w / 2 - 1, 14, () -> ">", () -> s.vaultPour = Math.min(Settings.MAX_VAULT, s.vaultPour + 1))
                .usable(() -> s.vaultPour < Settings.MAX_VAULT));
    }
}
