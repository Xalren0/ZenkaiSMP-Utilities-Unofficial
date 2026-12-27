package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * Vend les lots choisis, un par un : préparer le lot dans la barre, le prendre en main, vérifier,
 * envoyer /ah sell, attendre que le serveur retire l'objet, puis passer aussitôt au suivant.
 */
final class SellEngine {
    private SellEngine() {}

    private static final int STORAGE = 36, TIMEOUT = 100;
    /** Le serveur expulse au-delà de 200 (20 par commande, -1 par tick) : on garde une marge. */
    private static final int SPAM_LIMIT = 160;

    private enum State { NEXT, SEND, CONFIRM }

    private static final Deque<SellRules.Rule> queue = new ArrayDeque<>();
    private static State state = State.NEXT;
    private static boolean running;
    private static LocalPlayer owner;
    private static SellRules.Rule current;
    private static int slot, previous, swappedWith, ticks, sold, planned, spam;
    private static long total;
    private static String status = "";

    static boolean running() {
        return running;
    }

    static String status() {
        return status;
    }

    /** Les stacks reconnus, regroupés par objets réellement empilables entre eux. */
    private static List<List<Integer>> groups(Inventory inventory, SellRules.Rule rule) {
        List<List<Integer>> groups = new ArrayList<>();
        for (int i = 0; i < STORAGE; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || !rule.matches(SellRules.Look.of(stack))) continue;
            List<Integer> found = null;
            for (List<Integer> group : groups) {
                if (ItemStack.isSameItemSameTags(inventory.getItem(group.get(0)), stack)) found = group;
            }
            if (found == null) groups.add(found = new ArrayList<>());
            found.add(i);
        }
        return groups;
    }

    /**
     * Ce qui sera vendu : une entrée par lot. Les gros lots se servent d'abord, et un objet n'est
     * jamais compté deux fois.
     *
     * @param all vrai pour "tout vendre", sinon seulement les lots choisis
     */
    static List<SellRules.Rule> plan(boolean all) {
        List<SellRules.Rule> plan = new ArrayList<>();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return plan;
        Inventory inventory = player.getInventory();
        int[] left = new int[STORAGE];
        SellRules.Look[] looks = new SellRules.Look[STORAGE];
        for (int i = 0; i < STORAGE; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            left[i] = stack.getCount();
            looks[i] = SellRules.Look.of(stack);
        }
        List<SellRules.Rule> rules = new ArrayList<>(SellRules.get());
        rules.sort(Comparator.comparingInt((SellRules.Rule r) -> r.lot).reversed());
        for (SellRules.Rule rule : rules) {
            int wanted = all ? Integer.MAX_VALUE : rule.chosen;
            for (List<Integer> group : groups(inventory, rule)) {
                int have = 0;
                for (int i : group) have += left[i];
                for (; wanted > 0 && have >= rule.lot; wanted--, have -= rule.lot) {
                    plan.add(rule);
                    int need = rule.lot;
                    for (int i : group) {
                        int take = Math.min(need, left[i]);
                        left[i] -= take;
                        need -= take;
                    }
                }
            }
        }
        return plan;
    }

    private static int count(Inventory inventory, List<Integer> group) {
        int count = 0;
        for (int i : group) count += inventory.getItem(i).getCount();
        return count;
    }

    /** Lots possibles pour une seule consigne. */
    static int available(SellRules.Rule rule) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return 0;
        int lots = 0;
        Inventory inventory = player.getInventory();
        for (List<Integer> group : groups(inventory, rule)) lots += count(inventory, group) / rule.lot;
        return lots;
    }

    static void start(List<SellRules.Rule> plan) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (running || player == null || plan.isEmpty()) return;
        queue.clear();
        queue.addAll(plan);
        owner = player;
        running = true;
        state = State.NEXT;
        sold = 0;
        total = 0;
        planned = plan.size();
        status = progress();
    }

    private static String progress() {
        return L.t("Sold ", "Vendus ") + sold + "/" + planned + " - " + SellLogic.format(total) + " $";
    }

    static void stop(String why) {
        if (!running) return;
        running = false;
        queue.clear();
        if (state != State.NEXT && owner.getInventory().selected == slot) select(previous);
        status = why + " (" + progress() + ")";
        // Dans le chat : la raison reste lisible même si l'interface du serveur masque le reste.
        owner.displayClientMessage(Ui.text("[Zenkai] " + status), false);
    }

    private static void select(int index) {
        owner.getInventory().selected = index;
        owner.connection.send(new ServerboundSetCarriedItemPacket(index));
    }

    private static void click(int index, int button, ClickType type) {
        // Case de l'inventaire vers case du menu : la barre est après les 27 cases.
        int menuSlot = type == ClickType.SWAP || index >= 9 ? index : 36 + index;
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(owner.inventoryMenu.containerId, menuSlot,
                button, type, owner);
    }

    static void tick() {
        if (spam > 0) spam--;
        SellRules.Look.CACHE.clear();
        if (!running) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != owner || mc.level == null) {
            running = false;
            queue.clear();
            status = L.t("Stopped: disconnected", "Arrêt : déconnexion");
            return;
        }
        if (!(mc.screen instanceof SellScreen)) {
            stop(L.t("Stopped: menu closed", "Arrêt : menu fermé"));
            return;
        }
        if (owner.isDeadOrDying() || owner.isSpectator() || owner.containerMenu != owner.inventoryMenu
                || !owner.containerMenu.getCarried().isEmpty()) {
            stop(L.t("Stopped: inventory unavailable", "Arrêt : inventaire indisponible"));
            return;
        }
        if (state == State.NEXT) prepare();
        else if (state == State.SEND) send();
        else confirm();
    }

    /** Met exactement un lot dans la barre et le prend en main. */
    private static void prepare() {
        current = queue.peek();
        if (current == null) {
            stop(L.t("Done", "Terminé"));
            return;
        }
        Inventory inventory = owner.getInventory();
        List<Integer> group = null;
        for (List<Integer> g : groups(inventory, current)) {
            if (count(inventory, g) >= current.lot) {
                group = g;
                break;
            }
        }
        if (group == null) {
            stop(L.t("Stopped: not enough items left", "Arrêt : plus assez d'objets"));
            return;
        }
        previous = inventory.selected;
        swappedWith = -1;
        int exact = -1;
        for (int i : group) {
            if (inventory.getItem(i).getCount() == current.lot && (exact < 0 || i < 9)) exact = i;
        }
        if (exact >= 0 && exact < 9) {
            slot = exact;
        } else {
            slot = emptySlot(inventory, 0, 9);
            if (slot < 0) {
                // Barre pleine : l'objet tenu est mis de côté, puis remis après la vente.
                slot = previous;
                swappedWith = exact >= 0 ? exact : emptySlot(inventory, 9, STORAGE);
                if (swappedWith < 0) {
                    stop(L.t("Stopped: free one inventory slot", "Arrêt : libère une case de l'inventaire"));
                    return;
                }
                click(swappedWith, slot, ClickType.SWAP);
            } else if (exact >= 0) {
                click(exact, slot, ClickType.SWAP);
            }
            if (exact < 0) compose(inventory, group);
        }
        select(slot);
        state = State.SEND;
    }

    private static int emptySlot(Inventory inventory, int from, int to) {
        if (from == 0 && inventory.getItem(inventory.selected).isEmpty()) return inventory.selected;
        for (int i = from; i < to; i++) if (inventory.getItem(i).isEmpty()) return i;
        return -1;
    }

    /** Sépare ou rassemble des stacks dans la case vide, comme à la souris. */
    private static void compose(Inventory inventory, List<Integer> group) {
        int need = current.lot;
        for (int source : group) {
            // L'objet mis de côté a changé de place.
            int from = source == slot ? swappedWith : source;
            if (need == 0 || from < 0 || inventory.getItem(from).isEmpty()) continue;
            int count = inventory.getItem(from).getCount();
            click(from, 0, ClickType.PICKUP);
            if (count <= need) {
                click(slot, 0, ClickType.PICKUP);
                need -= count;
            } else {
                for (; need > 0; need--) click(slot, 1, ClickType.PICKUP);
                click(from, 0, ClickType.PICKUP);
            }
        }
    }

    /** Dernière vérification, puis la commande. */
    private static void send() {
        if (spam + 20 > SPAM_LIMIT) return;
        ItemStack hand = owner.getInventory().getItem(slot);
        if (owner.getInventory().selected != slot || hand.isEmpty() || hand.getCount() != current.lot
                || !current.matches(SellRules.Look.of(hand))) {
            stop(L.t("Stopped: wrong item in hand", "Arrêt : mauvais objet en main"));
            return;
        }
        owner.connection.sendCommand("ah sell " + current.price);
        spam += 20;
        ticks = 0;
        state = State.CONFIRM;
    }

    private static void confirm() {
        ItemStack hand = owner.getInventory().getItem(slot);
        if (!hand.isEmpty()) {
            if (++ticks > TIMEOUT) {
                stop(L.t("Stopped: the server did not take the item (market full?)",
                        "Arrêt : le serveur n'a pas pris l'objet (marché plein ?)"));
            }
            return;
        }
        sold++;
        total += current.price;
        queue.poll();
        if (current.chosen > 0) current.chosen--;
        if (swappedWith >= 0) click(swappedWith, slot, ClickType.SWAP);
        select(previous);
        state = State.NEXT;
        status = progress();
        if (queue.isEmpty()) stop(L.t("Done", "Terminé"));
    }
}
