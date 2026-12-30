package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Skin choisi pièce par pièce par-dessus l'armure portée, qui ne change pas. Les autres joueurs du mod le reçoivent par les
 * « parties de skin » (Skins), un code à la fois ; sans le mod, on voit l'armure portée.
 */
public final class Looks {
    private Looks() {}

    static final String CHAMPA = "champa", BEERUS = "dragonminez:beerus";
    /** Rien à cet emplacement : l'armure portée est cachée. */
    static final String NONE = "none";
    /** Entre deux codes : assez pour que le serveur transmette chacun. Entre deux messages : un lobby plein ne le fait pas parler sans arrêt. */
    private static final int STEP = 6, PAUSE = 300, SOON = 30, HEARD_MAX = 512;

    private static Map<String, ItemStack[]> sets;
    private static List<String> order = List.of();
    private static final Map<Item, String> KEYS = new HashMap<>();
    private static int list;

    private static final Map<UUID, LookLogic.Ear> HEARD = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, LookLogic.Ear> eldest) {
            return size() > HEARD_MAX;
        }
    };
    private static int[] mine = new int[LookLogic.PARTS];
    private static final Set<UUID> SERVED = new HashSet<>();
    private static int[] queue;
    private static int at, ticks, wait;
    private static boolean asked;
    private static Object link;

    private static final LookLogic.Held HELD = new LookLogic.Held();
    private static final Map<String, Set<String>> STORED = new HashMap<>();
    private static AbstractContainerMenu seen;
    private static UUID account;

    // ------------------------------------------------------------------ tenues

    /** Même ordre chez tous ceux qui ont les mêmes mods : il sert de numéro dans le message. */
    private static Map<String, ItemStack[]> sets() {
        if (sets != null) return sets;
        Map<String, ItemStack[]> found = new TreeMap<>();
        for (Wardrobe.Piece piece : Wardrobe.armors()) if (piece.id().startsWith("dragonminez:")) found.put(piece.id(), piece.armor());
        found.putAll(Wardrobe.skinSets());
        found.put(CHAMPA, Skins.pieces(Skins.CHAMPA));
        found.put(NONE, new ItemStack[]{ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY});
        List<String> ids = new ArrayList<>(found.keySet());
        if (ids.size() > 255) ids = new ArrayList<>(ids.subList(0, 255));
        found.keySet().retainAll(new HashSet<>(ids));
        KEYS.clear();
        found.forEach((id, pieces) -> {
            if (!id.startsWith("dragonminez:")) return;
            for (int i = 0; i < pieces.length; i++) if (!pieces[i].isEmpty()) KEYS.put(pieces[i].getItem(), LookLogic.key(id, i));
        });
        order = ids;
        list = String.join(",", ids).hashCode();
        return sets = found;
    }

    static boolean has(String set, int part) {
        ItemStack[] pieces = sets().get(set);
        return pieces != null && (set.equals(NONE) || !pieces[part].isEmpty());
    }

    static ItemStack piece(String set, int part) {
        ItemStack[] pieces = sets().get(set);
        return pieces == null ? ItemStack.EMPTY : pieces[part];
    }

    // ------------------------------------------------------------------ choix du joueur

    private static <T> T own(Map<String, T> all, java.util.function.Supplier<T> none) {
        Player me = Minecraft.getInstance().player;
        return me == null ? none.get() : all.computeIfAbsent(me.getUUID().toString(), key -> none.get());
    }

    static String chosen(int part) {
        return own(Settings.get().armorLooks, HashMap::new).getOrDefault(LookLogic.slot(part), "");
    }

    /** Vide : l'armure portée. Une pièce pas débloquée ne se choisit pas. */
    static boolean choose(int part, String set) {
        Map<String, String> look = own(Settings.get().armorLooks, HashMap::new);
        if (set.isEmpty()) look.remove(LookLogic.slot(part));
        else if (!has(set, part) || !unlocked(set, part)) return false;
        else {
            look.put(LookLogic.slot(part), set);
            // Une tenue entière cacherait la pièce choisie.
            Settings.get().champaSkin = false;
            if (OutfitPack.ADDED != null) OutfitPack.ADDED.choose(0);
        }
        refresh();
        return true;
    }

    static boolean unlocked(String set, int part) {
        if (set.equals(NONE) || LookRules.free()) return true;
        if (set.equals(CHAMPA)) set = BEERUS;
        ItemStack piece = piece(set, part);
        // Les tenues de /skins sont à toi quand le serveur le dit.
        if (set.startsWith("skin:")) return piece.hasTag() && Wardrobe.owned(Wardrobe.ARMOR, piece.getTag().getString("ZenkaiSkin"));
        return own(Settings.get().armorUnlocked, HashSet::new).contains(LookLogic.key(set, part));
    }

    private static void unlock(Set<String> pieces, String what) {
        if (pieces.isEmpty() || !own(Settings.get().armorUnlocked, HashSet::new).addAll(pieces)) return;
        Settings.get().save();
        Wardrobe.version++;
        Player me = Minecraft.getInstance().player;
        if (me != null) me.displayClientMessage(Ui.text(L.t("Unlocked in the wardrobe: %s", "Débloqué dans la garde-robe : %s").formatted(what)), true);
    }

    private static void refresh() {
        int[] now = new int[LookLogic.PARTS];
        sets();
        for (int i = 0; i < now.length; i++) {
            String set = chosen(i);
            now[i] = set.isEmpty() ? 0 : order.indexOf(set) + 1;
        }
        if (Arrays.equals(now, mine)) return;
        mine = now;
        asked = true;
        queue = null;
        wait = Math.min(wait, SOON);
    }

    private static boolean active() {
        for (int id : mine) if (id != 0) return true;
        return false;
    }

    // ------------------------------------------------------------------ lu pendant le dessin

    /** Pièce choisie par ce joueur à cet emplacement, ou null pour montrer l'armure portée. code : ce qu'il dit en ce moment. */
    static ItemStack shown(Player player, EquipmentSlot slot, int code) {
        int[] look = mine;
        if (player != Minecraft.getInstance().player) {
            LookLogic.Ear ear = LookLogic.speaks(code) ? HEARD.get(player.getUUID()) : null;
            look = ear == null ? null : ear.look;
        }
        int id = look == null ? 0 : look[slot.getIndex()];
        if (id == 0 || id > order.size()) return null;
        String set = order.get(id - 1);
        if (set.equals(NONE)) return ItemStack.EMPTY;
        ItemStack piece = piece(set, slot.getIndex());
        return piece.isEmpty() ? null : piece;
    }

    /** Code à dire maintenant, 0 : rien. */
    static int code() {
        return queue != null ? queue[at] : active() ? LookLogic.REST : 0;
    }

    static boolean talking() {
        return queue != null;
    }

    // ------------------------------------------------------------------ à chaque tick

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            queue = null;
            return;
        }
        if (!mc.player.getUUID().equals(account)) {
            account = mc.player.getUUID();
            STORED.clear();
            refresh();
        }
        if (link != mc.getConnection()) {
            link = mc.getConnection();
            SERVED.clear();
            queue = null;
            wait = SOON;
        }
        sets();
        for (AbstractClientPlayer other : mc.level.players()) {
            if (other == mc.player) continue;
            int code = Skins.said(other);
            if (LookLogic.speaks(code)) HEARD.computeIfAbsent(other.getUUID(), key -> new LookLogic.Ear()).hear(code, list);
        }
        talk(mc);
        if (++ticks % 20 == 0 && mc.player.tickCount > 100) hold(mc);
    }

    /** Le message part au changement, puis quand un nouveau joueur arrive. */
    private static void talk(Minecraft mc) {
        if (queue != null) {
            if (++wait < STEP) return;
            wait = 0;
            if (++at < queue.length) return;
            queue = null;
            wait = PAUSE;
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (ticks % 20 != 0 || !active() || !Skins.armored(mc.player)) return;
        for (AbstractClientPlayer other : mc.level.players()) if (other != mc.player && SERVED.add(other.getUUID())) asked = true;
        if (!asked) return;
        asked = false;
        // Dit deux fois : un code perdu en route ne prive personne.
        int[] once = LookLogic.encode(mine, list);
        queue = Arrays.copyOf(once, once.length * 2 + 1);
        queue[once.length] = LookLogic.REST;
        System.arraycopy(once, 0, queue, once.length + 1, once.length);
        at = 0;
    }

    private static void note(ItemStack stack, Set<String> to) {
        String key = stack.isEmpty() ? null : KEYS.get(stack.getItem());
        if (key != null) to.add(key);
    }

    /** Pièces portées, rangées dans un vault, l'ender chest ou un coffre choisi du joueur. */
    private static void hold(Minecraft mc) {
        Set<String> own = new HashSet<>(), carried = new HashSet<>();
        Inventory inventory = mc.player.getInventory();
        for (ItemStack stack : inventory.armor) note(stack, own);
        for (int i = 0; i < inventory.getContainerSize(); i++) note(inventory.getItem(i), carried);
        note(mc.player.containerMenu.getCarried(), carried);
        String place = mc.screen instanceof AbstractContainerScreen<?> screen ? place(screen) : null;
        AbstractContainerMenu menu = place == null ? null : mc.player.containerMenu;
        // Au premier passage, le contenu n'est peut-être pas encore arrivé.
        if (menu != null && menu == seen && menu.getStateId() != 0) {
            Set<String> inside = new HashSet<>();
            for (Slot slot : menu.slots) if (!(slot.container instanceof Inventory)) note(slot.getItem(), inside);
            STORED.put(place, inside);
        }
        seen = menu;
        STORED.values().forEach(own::addAll);
        Set<String> known = own(Settings.get().armorUnlocked, HashSet::new), ready = HELD.update(own, carried, System.currentTimeMillis());
        ready.removeAll(known);
        if (!ready.isEmpty()) unlock(ready, names(ready));
    }

    private static String place(AbstractContainerScreen<?> screen) {
        String title = ChatLogic.plain(screen.getTitle().getString());
        if (VaultLogic.isVault(title, false, -1)) return "vault " + title;
        if (screen.getTitle().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text && text.getKey().equals("container.enderchest")) return "ender";
        return ChestBook.place();
    }

    private static String names(Set<String> pieces) {
        String key = pieces.iterator().next();
        int hash = key.lastIndexOf('#');
        String first = ChatLogic.plain(piece(key.substring(0, hash), Integer.parseInt(key.substring(hash + 1))).getHoverName().getString());
        return pieces.size() == 1 ? first : first + " +" + (pieces.size() - 1);
    }

    /** Achat annoncé par le serveur : débloqué tout de suite. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.Player || Minecraft.getInstance().player == null) return;
        String line = ChatLogic.plain(event.getMessage().getString()).strip(), outfit = LookLogic.gems(line), item = outfit == null ? LookLogic.market(line) : null;
        if (outfit == null && item == null) return;
        sets();
        Set<String> bought = new HashSet<>();
        if (outfit != null) {
            for (String set : Shops.named(outfit)) for (int i = 0; i < LookLogic.PARTS; i++) if (has(set, i)) bought.add(LookLogic.key(set, i));
        } else KEYS.forEach((piece, key) -> {
            if (Shops.sameItem(new ItemStack(piece), item)) bought.add(key);
        });
        unlock(bought, outfit != null ? outfit : item);
    }
}
