package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.emote.EmoteLogic;
import fr.zenkaismputilities.emote.EmotePlay;
import fr.zenkaismputilities.emote.Stance;
import fr.zenkaismputilities.form.FormLook;
import fr.zenkaismputilities.item.ChestBook;
import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.item.VaultLogic;
import fr.zenkaismputilities.ui.Ui;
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
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.contents.TranslatableContents;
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

/**
 * Skin chosen piece by piece over the worn armour, which does not change. The other players of the mod receive it through the "skin
 * parts" (Skins), one code at a time; without the mod, the worn armour is seen.
 */
public final class Looks {
    private Looks() {}

    static final String CHAMPA = "champa", BEERUS = "dragonminez:beerus";
    /** Nothing in this slot: the worn armour is hidden. */
    static final String NONE = "none";
    /**
     * Ticks between two codes, only lengthened when the server skips some. Between two series: a full lobby does not make it speak all
     * the time.
     */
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
    private static boolean asked, teach, wanted, heardMyself, bodyAsked, bodyTold;
    /** The message in progress is a piece of the tattoos and beard (Bodies), which only speaks when nothing else has to be said. */
    private static boolean lent;
    /** Something was hidden since the game started: someone may still believe it, so "nothing" is said too. */
    private static boolean limbsOnce, traitsOnce;
    private static int traits;
    /** Senzu told to the others, -1 until the player holds one: nobody needs it before. */
    private static int senzuwarma = -1;
    /** Body shown over the form, -1 until the player chooses one. */
    private static int form = -1;
    /** Pose held at rest, -1 until the player chooses one. */
    private static int stance = -1;
    /** Emote said last (EmotePlay), one still to say, and true while the current one goes on: newcomers must see it. */
    private static int emote;
    private static boolean emoteAsked, emoteLasts;
    /** Same for the pieces: removing them is no longer enough to make them forgotten, the hidden parts keep speaking. */
    private static boolean looksOnce;
    /** The player's own message, as the server passes it on. */
    private static LookLogic.Ear ECHO = new LookLogic.Ear();
    /** Outfits already learnt by the players present. */
    private static final Set<Integer> TAUGHT = new HashSet<>();
    private static Object link;

    private static final LookLogic.Held HELD = new LookLogic.Held();
    private static final Map<String, Set<String>> STORED = new HashMap<>();
    private static AbstractContainerMenu seen;
    private static UUID account;

    // ------------------------------------------------------------------ outfits

    /** Same order for everyone with the same mods: it is used as a number in the message. */
    private static Map<String, ItemStack[]> sets() {
        if (sets != null) return sets;
        Map<String, ItemStack[]> found = new TreeMap<>();
        for (WardrobeList.Piece piece : WardrobeList.armors()) if (piece.id().startsWith("dragonminez:")) found.put(piece.id(), piece.armor());
        found.putAll(WardrobeList.skinSets());
        found.put(CHAMPA, Skins.champa());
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

    // ------------------------------------------------------------------ player's choice

    private static <T> T own(Map<String, T> all, Supplier<T> none) {
        Player me = Minecraft.getInstance().player;
        return me == null ? none.get() : all.computeIfAbsent(me.getUUID().toString(), key -> none.get());
    }

    static String chosen(int part) {
        return own(Settings.get().wardrobe.armorLooks, HashMap::new).getOrDefault(LookLogic.slot(part), "");
    }

    /** Empty: the worn armour. A piece that is not unlocked cannot be chosen. */
    public static boolean choose(int part, String set) {
        Map<String, String> look = own(Settings.get().wardrobe.armorLooks, HashMap::new);
        if (set.isEmpty()) look.remove(LookLogic.slot(part));
        else if (!has(set, part) || !unlocked(set, part)) return false;
        else {
            look.put(LookLogic.slot(part), set);
            // A whole outfit would hide the chosen piece.
            Settings.get().wardrobe.champaSkin = false;
        }
        refresh();
        return true;
    }

    static boolean unlocked(String set, int part) {
        if (set.equals(NONE)) return true;
        if (set.equals(CHAMPA)) set = BEERUS;
        ItemStack piece = piece(set, part);
        // The outfits of /skins belong to the player when the server says so.
        if (set.startsWith("skin:")) return piece.hasTag() && WardrobeList.owned(WardrobeList.ARMOR, piece.getTag().getString("ZenkaiSkin"));
        return own(Settings.get().wardrobe.armorUnlocked, HashSet::new).contains(LookLogic.key(set, part));
    }

    private static void unlock(Set<String> pieces, String what) {
        if (pieces.isEmpty() || !own(Settings.get().wardrobe.armorUnlocked, HashSet::new).addAll(pieces)) return;
        Settings.get().save();
        WardrobeList.changed();
        Player me = Minecraft.getInstance().player;
        if (me != null) me.displayClientMessage(Ui.text(L.t("Unlocked in the wardrobe: %s").formatted(what)), true);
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
        if (traits != Traits.mine()) {
            traits = Traits.mine();
            traitsOnce = true;
            bodyChanged();
        }
        Player me = Minecraft.getInstance().player;
        int pick = Settings.get().wardrobe.senzuwarmaPick;
        if (pick != senzuwarma && (senzuwarma >= 0 || pick > 0 && me != null && Senzuwarma.held(me))) {
            senzuwarma = pick;
            bodyChanged();
        }
        int body = FormLook.number();
        if (body != form && (form >= 0 || body > 0)) {
            form = body;
            bodyChanged();
        }
        int pose = Stance.mine();
        if (pose != stance && (stance >= 0 || pose > 0)) {
            stance = pose;
            bodyChanged();
        }
        for (int[] look : presets()) {
            wanted |= any(look);
            if (LookLogic.clear(LookLogic.number(look, list), TAUGHT)) teach = true;
        }
        if (!changed) return;
        // Whoever is away will not hear it: to be said again when they return.
        var level = Minecraft.getInstance().level;
        if (level != null) SERVED.removeIf(id -> level.getPlayerByUUID(id) == null);
        asked = true;
        quietUntil = 0;
        verify = 0;
        // Some presets have not been fully learnt: it will be said again afterwards.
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

    /** Champa in place of Beerus: said as a chosen piece, the only message the others are sure to receive. */
    private static boolean champa(int part) {
        Player me = Minecraft.getInstance().player;
        if (me == null || !Settings.get().wardrobe.champaSkin) return false;
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor() && slot.getIndex() == part) return Skins.overBeerus(me, slot);
        return false;
    }

    /** True when this player has something to say: a chosen piece, or a preset to make known. */
    private static boolean active() {
        return wanted;
    }

    // ------------------------------------------------------------------ read while drawing

    /** Piece chosen by this player in this slot, or null to show the worn armour. code: what they are saying now. */
    public static ItemStack shown(Player player, EquipmentSlot slot, int code) {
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

    /** Code to say now, 0: nothing. */
    public static int code() {
        return queue != null ? queue[at] : active() || personal() ? LookLogic.REST : 0;
    }

    /** Something other than pieces is said: hidden body parts, or choices that follow the player. */
    static boolean personal() {
        return Limbs.mine() != 0 || traits != 0 || senzuwarma > 0 || form > 0 || stance > 0 || Bodies.speaks();
    }

    private static LookLogic.Ear ear(Player player) {
        return Skins.speaks(player) ? HEARD.get(player.getUUID()) : null;
    }

    /** Body parts hidden by another player. */
    static int limbs(Player player) {
        LookLogic.Ear ear = ear(player);
        return ear == null ? 0 : ear.limbs;
    }

    /** Choices of another player (Traits). */
    static int traits(Player player) {
        LookLogic.Ear ear = ear(player);
        return ear == null ? 0 : ear.traits;
    }

    /** Senzu of another player; the plain one without the mod, or before they said anything. */
    public static int senzuwarma(Player player) {
        LookLogic.Ear ear = ear(player);
        return ear == null ? 0 : ear.senzuwarma;
    }

    /** Body shown by another player over their form (FormLook). */
    public static int formLook(Player player) {
        LookLogic.Ear ear = ear(player);
        return ear == null ? 0 : ear.form;
    }

    /** Pose held at rest by another player (Stance). */
    public static int stance(Player player) {
        LookLogic.Ear ear = ear(player);
        return ear == null ? 0 : ear.stance;
    }

    /** Said at once, before everything else: an emote is live. 0 stops it. */
    public static void emote(int id, boolean lasts) {
        emote = EmoteLogic.say(id, emote);
        emoteLasts = lasts;
        emoteAsked = true;
        // What was being said will be said again afterwards.
        if (queue == null) return;
        asked |= looksOnce;
        bodyAsked |= tellsAny();
        quietUntil = 0;
        teach = true;
        teachAfter = ticks + SOON * 2;
        queue = null;
    }

    static void limbsChanged() {
        limbsOnce = true;
        bodyChanged();
    }

    private static void bodyChanged() {
        // Whoever is away will not hear it: to be said again when they return.
        var level = Minecraft.getInstance().level;
        if (level != null) SERVED.removeIf(id -> level.getPlayerByUUID(id) == null);
        bodyAsked = true;
        quietUntil = 0;
        verify = 0;
        // What was being said will be said again afterwards.
        if (queue != null) {
            asked |= looksOnce;
            teach = true;
            teachAfter = ticks + SOON * 2;
            idle = 0;
            queue = null;
        }
    }

    /** A message about the body is in progress: it goes before a whole outfit. */
    static boolean tellsBody() {
        return queue != null && (bodyTold || lent);
    }

    static boolean talking() {
        return queue != null;
    }

    // ------------------------------------------------------------------ on every tick

    public static void tick(Minecraft mc) {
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
            limbsOnce |= Limbs.mine() != 0;
            traitsOnce |= Traits.mine() != 0;
            emoteAsked = false;
            bodyAsked = tellsAny();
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

    /** Codes said by this player, read as soon as the server passes them on: two may arrive during the same tick. */
    public static void heard(Player player) {
        int code = Skins.spoken(player);
        Layers.read(player, Skins.heard(player));
        Bodies.heard(player, code);
        if (player == Minecraft.getInstance().player) {
            heardMyself |= code != 0;
            ECHO.hear(code, list);
        } else if (LookLogic.speaks(code)) {
            LookLogic.Ear ear = HEARD.computeIfAbsent(player.getUUID(), key -> new LookLogic.Ear());
            int before = ear.emote;
            ear.hear(code, list);
            if (ear.emote != before) EmotePlay.heard(player, ear.emote);
        }
    }

    /** The message goes on a change, then when a new player arrives. */
    private static void talk(Minecraft mc) {
        if (emoteAsked) {
            emoteAsked = false;
            bodyTold = true;
            // Otherwise its end would count as the end of a piece of the tattoos.
            lent = false;
            // Twice: a code lost on the way stops nothing.
            int[] said = LookLogic.emote(emote);
            firstEnd = said.length;
            teachFrom = Integer.MAX_VALUE;
            queue = join(List.of(said, said));
            at = wait = 0;
            return;
        }
        if (queue != null) {
            speak();
            return;
        }
        // Without armour, chosen pieces are not visible, but hidden parts are.
        boolean pieces = (active() || looksOnce && personal()) && Skins.armored(mc.player);
        if (verify > 0 && --verify == 0 && heardMyself && step < STEP_MAX) check(pieces);
        if (!pieces && !tellsAny() && !bodyAsked) {
            idle = 0;
            lend();
            return;
        }
        idle = Skins.armored(mc.player) && code() == LookLogic.REST ? idle + 1 : 0;
        if (ticks % 20 == 0) around(mc);
        boolean teaching = pieces && teach && ticks >= teachAfter && !SERVED.isEmpty();
        if (!(asked && pieces) && !teaching && !bodyAsked || ticks < quietUntil) {
            lend();
            return;
        }
        compose(pieces, teaching);
    }

    /** Nothing of ours to say: one piece of the tattoos and beard. Anything of ours stops it, and it is then said again. */
    private static void lend() {
        int[] piece = Bodies.next();
        if (piece == null) return;
        queue = piece;
        firstEnd = queue.length;
        teachFrom = Integer.MAX_VALUE;
        lent = true;
        at = wait = 0;
    }

    /** The server skips some codes: everything is said more slowly. */
    public static void slower() {
        if (step < STEP_MAX) step++;
    }

    /** Next code of the message in progress. */
    private static void speak() {
        if (++wait < pace(at)) return;
        wait = 0;
        if (++at < queue.length) return;
        queue = null;
        idle = step;
        if (lent) Bodies.said();
        else verify = 40;
    }

    /** Compares what the server sent back with what was said. When it did not pass everything on: the same thing, more slowly. */
    private static void check(boolean pieces) {
        boolean lostLook = pieces && !Arrays.equals(ECHO.look, mine), lostBody = ECHO.limbs != Limbs.mine() || ECHO.traits != traits
                || ECHO.senzuwarma != Math.max(0, senzuwarma) || ECHO.form != Math.max(0, form) || ECHO.stance != Math.max(0, stance)
                || emoteLasts && ECHO.emote != emote;
        if (!lostLook && !lostBody) return;
        step++;
        asked |= lostLook;
        bodyAsked |= lostBody;
        quietUntil = 0;
    }

    /** New players around: everything is said to them. */
    private static void around(Minecraft mc) {
        // Gone from the server: their game may have been restarted, everything will be said to them again.
        SERVED.removeIf(id -> mc.getConnection().getPlayerInfo(id) == null && mc.level.getPlayerByUUID(id) == null);
        for (AbstractClientPlayer other : mc.level.players()) {
            if (other == mc.player || !SERVED.add(other.getUUID())) continue;
            asked |= looksOnce;
            bodyAsked |= tellsAny();
            teach = true;
        }
    }

    /** Writes the next message: the pieces worn, the body, then the presets the others can learn ahead. */
    private static void compose(boolean pieces, boolean teaching) {
        boolean asking = asked && pieces;
        int number = LookLogic.number(mine, list);
        List<int[]> says = new ArrayList<>();
        if (bodyAsked) body(says);
        // Learnt ahead: worn right away, without waiting for the whole message.
        if (asking && TAUGHT.contains(number)) says.add(LookLogic.select(mine, list));
        // Said twice: a code lost on the way deprives nobody.
        if (asking) says.add(LookLogic.encode(mine, list));
        if (bodyAsked) body(says);
        if (asking) says.add(LookLogic.encode(mine, list));
        firstEnd = says.isEmpty() ? 0 : join(says.subList(0, says.size() - 1)).length;
        teachFrom = Integer.MAX_VALUE;
        if (asking || bodyAsked) quietUntil = ticks + PAUSE;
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
        bodyTold = bodyAsked;
        bodyAsked = false;
        // Presets to learn, but none: an empty message would stop Skins.
        if (says.isEmpty()) return;
        queue = join(says);
        lent = false;
        // Already at rest for long enough: its first code is said.
        at = queue.length > 1 && queue[0] == LookLogic.REST && idle > step ? 1 : 0;
        wait = 0;
    }

    private static void body(List<int[]> says) {
        if (limbsOnce) says.add(LookLogic.limbs(Limbs.mine()));
        if (traitsOnce) says.add(LookLogic.traits(traits));
        if (senzuwarma >= 0) says.add(LookLogic.senzuwarma(senzuwarma));
        if (form >= 0) says.add(LookLogic.form(form));
        if (stance >= 0) says.add(LookLogic.stance(stance));
        if (emoteLasts) says.add(LookLogic.emote(emote));
    }

    /** Something about the body was said since the game started, or must be. */
    private static boolean tellsAny() {
        return limbsOnce || traitsOnce || senzuwarma >= 0 || form >= 0 || stance >= 0 || emoteLasts;
    }

    /** A rest between two messages, without saying the same code twice in a row. */
    private static int[] join(List<int[]> says) {
        List<Integer> all = new ArrayList<>();
        for (int[] say : says) {
            if (!all.isEmpty() && say[0] != LookLogic.REST) all.add(LookLogic.REST);
            for (int code : say) if (all.isEmpty() || all.get(all.size() - 1) != code) all.add(code);
        }
        return all.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Duration of this code in ticks. The second sending and the announcements, which nobody is waiting for, take their time. */
    private static int pace(int index) {
        return index < firstEnd ? step : index >= teachFrom ? step + 1 : step * 2;
    }

    /** Outfits of the player's presets, with the pieces they do not change. */
    private static List<int[]> presets() {
        List<int[]> looks = new ArrayList<>();
        for (WardrobeSettings.SkinPreset preset : Wardrobe.presets()) {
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

    /** Pieces worn, stored in a vault, the ender chest or a chest chosen by the player. */
    private static void hold(Minecraft mc) {
        Set<String> own = new HashSet<>(), carried = new HashSet<>();
        Inventory inventory = mc.player.getInventory();
        for (ItemStack stack : inventory.armor) note(stack, own);
        for (int i = 0; i < inventory.getContainerSize(); i++) note(inventory.getItem(i), carried);
        note(mc.player.containerMenu.getCarried(), carried);
        String place = mc.screen instanceof AbstractContainerScreen<?> screen ? place(screen) : null;
        AbstractContainerMenu menu = place == null ? null : mc.player.containerMenu;
        // On the first pass, the content may not have arrived yet.
        if (menu != null && menu == seen && menu.getStateId() != 0) {
            Set<String> inside = new HashSet<>();
            for (Slot slot : menu.slots) if (!(slot.container instanceof Inventory)) note(slot.getItem(), inside);
            STORED.put(place, inside);
        }
        seen = menu;
        STORED.values().forEach(own::addAll);
        Set<String> known = own(Settings.get().wardrobe.armorUnlocked, HashSet::new),
                ready = HELD.update(own, carried, System.currentTimeMillis());
        ready.removeAll(known);
        if (!ready.isEmpty()) unlock(ready, names(ready));
    }

    private static String place(AbstractContainerScreen<?> screen) {
        String title = ChatLogic.plain(screen.getTitle().getString());
        if (VaultLogic.isVault(title, false, -1)) return "vault " + title;
        if (screen.getTitle().getContents() instanceof TranslatableContents text && text.getKey()
                .equals("container.enderchest")) return "ender";
        return ChestBook.place();
    }

    private static String names(Set<String> pieces) {
        String key = pieces.iterator().next();
        int hash = key.lastIndexOf('#');
        String first = ChatLogic.plain(piece(key.substring(0, hash), Integer.parseInt(key.substring(hash + 1))).getHoverName().getString());
        return pieces.size() == 1 ? first : first + " +" + (pieces.size() - 1);
    }

    /** Purchase announced by the server: unlocked right away. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.Player || Minecraft.getInstance().player == null) return;
        String line = ChatLogic.plain(event.getMessage().getString()).strip(), outfit = LookLogic.gems(line),
                item = outfit == null ? LookLogic.market(line) : null;
        if (outfit == null && item == null) return;
        sets();
        Set<String> bought = new HashSet<>();
        if (outfit != null) {
            for (String set : Shops.named(outfit)) for (int i = 0; i < LookLogic.PARTS; i++) if (has(set, i))
                bought.add(LookLogic.key(set, i));
        } else KEYS.forEach((piece, key) -> {
            if (Shops.sameItem(new ItemStack(piece), item)) bought.add(key);
        });
        unlock(bought, outfit != null ? outfit : item);
    }
}
