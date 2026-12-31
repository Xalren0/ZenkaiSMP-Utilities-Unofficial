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
    /** Ticks entre deux codes, allongés seulement si le serveur en saute. Entre deux séries : un lobby plein ne le fait pas parler sans arrêt. */
    private static final int STEP = 2, STEP_MAX = 6, PAUSE = 100, TEACH_PAUSE = 1200, SOON = 30, HEARD_MAX = 512, TAUGHT_MAX = 8;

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
    private static int at, ticks, wait, step = STEP, firstEnd, teachFrom, verify, quietUntil, teachAfter, idle;
    private static boolean asked, teach, wanted, heardMyself, limbsAsked, limbsTold;
    /** J'ai caché quelque chose depuis le lancement du jeu : quelqu'un peut encore le croire, « rien » se dit aussi. */
    private static boolean limbsOnce;
    /** Pareil pour les pièces : les enlever ne suffit plus à les faire oublier, les parties cachées gardent la parole. */
    private static boolean looksOnce;
    /** Mon propre message, tel que le serveur le transmet. */
    private static LookLogic.Ear ECHO = new LookLogic.Ear();
    /** Tenues déjà apprises par les joueurs présents. */
    private static final Set<Integer> TAUGHT = new HashSet<>();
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
        sets();
        int[] now = new int[LookLogic.PARTS];
        for (int i = 0; i < now.length; i++) {
            String set = chosen(i);
            if (set.isEmpty() && champa(i)) set = CHAMPA;
            now[i] = set.isEmpty() ? 0 : order.indexOf(set) + 1;
        }
        boolean changed = !Arrays.equals(now, mine);
        mine = now;
        wanted = any(mine);
        looksOnce |= wanted;
        for (int[] look : presets()) {
            wanted |= any(look);
            if (LookLogic.clear(LookLogic.number(look, list), TAUGHT)) teach = true;
        }
        if (!changed) return;
        // Qui n'est pas là ne l'entendra pas : à redire à son retour.
        var level = Minecraft.getInstance().level;
        if (level != null) SERVED.removeIf(id -> level.getPlayerByUUID(id) == null);
        asked = true;
        quietUntil = 0;
        verify = 0;
        // Des présets n'ont pas fini d'être appris : ce sera redit après.
        if (queue != null && at >= teachFrom) {
            teach = true;
            teachAfter = ticks + SOON * 2;
        }
        if (queue != null) idle = 0;
        queue = null;
    }

    private static boolean any(int[] look) {
        for (int id : look) if (id != 0) return true;
        return false;
    }

    /** Champa à la place de Beerus : dit comme une pièce choisie, le seul message que les autres reçoivent à coup sûr. */
    private static boolean champa(int part) {
        Player me = Minecraft.getInstance().player;
        if (me == null || !Settings.get().champaSkin) return false;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor() && slot.getIndex() == part) return Skins.overBeerus(me, slot);
        return false;
    }

    /** Vrai si ce joueur a quelque chose à dire : une pièce choisie, ou un préset à faire connaître. */
    private static boolean active() {
        return wanted;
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
        return queue != null ? queue[at] : active() || Limbs.mine() != 0 ? LookLogic.REST : 0;
    }

    /** Parties du corps cachées par un autre joueur. */
    static int limbs(Player player) {
        LookLogic.Ear ear = Skins.speaks(player) ? HEARD.get(player.getUUID()) : null;
        return ear == null ? 0 : ear.limbs;
    }

    static void limbsChanged() {
        limbsOnce = true;
        // Qui n'est pas là ne l'entendra pas : à redire à son retour.
        var level = Minecraft.getInstance().level;
        if (level != null) SERVED.removeIf(id -> level.getPlayerByUUID(id) == null);
        limbsAsked = true;
        quietUntil = 0;
        verify = 0;
        // Ce qui était en train d'être dit sera redit après.
        if (queue != null) {
            asked |= looksOnce;
            teach = true;
            teachAfter = ticks + SOON * 2;
            idle = 0;
            queue = null;
        }
    }

    /** Un message de parties cachées est en cours : il passe avant une tenue entière. */
    static boolean tellsLimbs() {
        return queue != null && limbsTold;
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
            ECHO = new LookLogic.Ear();
            TAUGHT.clear();
            asked = looksOnce;
            limbsAsked = limbsOnce |= Limbs.mine() != 0;
            verify = idle = 0;
            quietUntil = teachAfter = ticks + SOON;
        }
        sets();
        for (AbstractClientPlayer other : mc.level.players()) {
            if (other == mc.player) continue;
            heard(other);
        }
        talk(mc);
        if (++ticks % 20 == 0) {
            refresh();
            if (mc.player.tickCount > 100) hold(mc);
        }
    }

    /** Codes dits par ce joueur, lus dès que le serveur les transmet : deux peuvent arriver pendant le même tick. */
    public static void heard(Player player) {
        int code = Skins.spoken(player);
        if (player == Minecraft.getInstance().player) {
            heardMyself |= code != 0;
            ECHO.hear(code, list);
        } else if (LookLogic.speaks(code)) HEARD.computeIfAbsent(player.getUUID(), key -> new LookLogic.Ear()).hear(code, list);
    }

    /** Le message part au changement, puis quand un nouveau joueur arrive. */
    private static void talk(Minecraft mc) {
        if (queue != null) {
            if (++wait < pace(at)) return;
            wait = 0;
            if (++at < queue.length) return;
            queue = null;
            idle = step;
            verify = 40;
            return;
        }
        // Sans armure, les pièces choisies ne se voient pas, mais les parties cachées si.
        boolean pieces = (active() || looksOnce && Limbs.mine() != 0) && Skins.armored(mc.player);
        if (verify > 0 && --verify == 0 && heardMyself && step < STEP_MAX) {
            boolean lostLook = pieces && !Arrays.equals(ECHO.look, mine), lostLimbs = ECHO.limbs != Limbs.mine();
            if (lostLook || lostLimbs) {
                // Le serveur n'a pas tout transmis : la même chose, plus lentement.
                step++;
                asked |= lostLook;
                limbsAsked |= lostLimbs;
                quietUntil = 0;
            }
        }
        if (!pieces && !limbsOnce && !limbsAsked) {
            idle = 0;
            return;
        }
        idle = Skins.armored(mc.player) && code() == LookLogic.REST ? idle + 1 : 0;
        if (ticks % 20 == 0) {
            // Parti du serveur : son jeu a pu être relancé, tout lui sera redit.
            SERVED.removeIf(id -> mc.getConnection().getPlayerInfo(id) == null && mc.level.getPlayerByUUID(id) == null);
            for (AbstractClientPlayer other : mc.level.players()) {
                if (other == mc.player || !SERVED.add(other.getUUID())) continue;
                asked |= looksOnce;
                limbsAsked |= limbsOnce;
                teach = true;
            }
        }
        boolean asking = asked && pieces, teaching = pieces && teach && ticks >= teachAfter && !SERVED.isEmpty();
        if (!asking && !teaching && !limbsAsked || ticks < quietUntil) return;
        int number = LookLogic.number(mine, list);
        List<int[]> says = new ArrayList<>();
        if (limbsAsked) says.add(LookLogic.limbs(Limbs.mine()));
        // Apprise d'avance : portée tout de suite, sans attendre le message entier.
        if (asking && TAUGHT.contains(number)) says.add(LookLogic.select(mine, list));
        // Dit deux fois : un code perdu en route ne prive personne.
        if (asking) says.add(LookLogic.encode(mine, list));
        if (limbsAsked) says.add(LookLogic.limbs(Limbs.mine()));
        if (asking) says.add(LookLogic.encode(mine, list));
        firstEnd = says.isEmpty() ? 0 : join(says.subList(0, says.size() - 1)).length;
        teachFrom = Integer.MAX_VALUE;
        if (asking || limbsAsked) quietUntil = ticks + PAUSE;
        if (teaching) {
            teachFrom = says.isEmpty() ? 0 : join(says).length;
            TAUGHT.clear();
            TAUGHT.add(number);
            for (int[] look : presets()) {
                int next = LookLogic.number(look, list);
                if (!LookLogic.clear(next, TAUGHT)) continue;
                TAUGHT.add(next);
                says.add(LookLogic.announce(look, list));
            }
            teachAfter = ticks + TEACH_PAUSE;
            teach = false;
        }
        if (pieces) TAUGHT.add(number);
        asked &= !asking;
        limbsTold = limbsAsked;
        limbsAsked = false;
        // Des présets à apprendre, mais aucun : un message vide arrêterait Skins.
        if (says.isEmpty()) return;
        queue = join(says);
        // Déjà au repos depuis assez longtemps : son premier code est dit.
        at = queue.length > 1 && queue[0] == LookLogic.REST && idle > step ? 1 : 0;
        wait = 0;
    }

    /** Un temps de repos entre deux messages, sans dire deux fois de suite le même code. */
    private static int[] join(List<int[]> says) {
        List<Integer> all = new ArrayList<>();
        for (int[] say : says) {
            if (!all.isEmpty() && say[0] != LookLogic.REST) all.add(LookLogic.REST);
            for (int code : say) if (all.isEmpty() || all.get(all.size() - 1) != code) all.add(code);
        }
        return all.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Durée de ce code en ticks. Le deuxième envoi et les annonces, que personne n'attend, prennent leur temps. */
    private static int pace(int index) {
        return index < firstEnd ? step : index >= teachFrom ? step + 1 : step * 2;
    }

    /** Tenues des présets du joueur, avec les pièces qu'elles ne changent pas. */
    private static List<int[]> presets() {
        List<int[]> looks = new ArrayList<>();
        for (Settings.SkinPreset preset : Wardrobe.presets()) {
            int[] look = new int[LookLogic.PARTS];
            boolean any = false;
            for (int i = 0; i < look.length; i++) {
                String set = preset.slots.get(LookLogic.slot(i));
                any |= set != null;
                look[i] = set == null ? mine[i] : set.isEmpty() ? 0 : has(set, i) && unlocked(set, i) ? order.indexOf(set) + 1 : 0;
            }
            if (any && looks.size() < TAUGHT_MAX) looks.add(look);
        }
        return looks;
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
