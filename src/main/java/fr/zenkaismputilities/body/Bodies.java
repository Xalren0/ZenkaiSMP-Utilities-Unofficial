package fr.zenkaismputilities.body;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.wardrobe.Looks;
import fr.zenkaismputilities.wardrobe.LongMail;
import fr.zenkaismputilities.wardrobe.Skins;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;

/** Look of each player: the one chosen here, and those received from the other players of the mod through the skin parts (Looks). */
public final class Bodies {
    private Bodies() {}

    private static final int HEARD_MAX = 256;
    private static final BodyLook NOTHING = new BodyLook();

    /** What a player said. */
    private static final class Other {
        private final LongMail.Ear ear = new LongMail.Ear();
        private BodyLook look;
        /** A new object on each change, like the look: this is how the drawing knows it. */
        private Map<Integer, Design> designs = Map.of();
        private List<Lock> beard = List.of();
    }

    private static final Map<UUID, Other> HEARD = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Other> eldest) {
            return size() > HEARD_MAX;
        }
    };
    private static final Courier COURIER = new Courier();
    private static final Set<UUID> SERVED = new HashSet<>();
    /** Worn now, of the base form, of the last form preset (or null), and shown in the page (or null). */
    private static BodyLook mine = NOTHING, base = NOTHING, held, shown;
    /** Designs of a whole look that is only tried on (show), or null. */
    private static Map<Integer, Design> triedDesigns;
    private static String form = "", stack = "";
    private static Map<Integer, Design> designs = Map.of();
    private static List<Lock> beard = List.of(), tried;
    /** Said to the others: made again on a change only. */
    private static byte[][] contents;
    private static UUID account;
    private static Object link;
    private static long ticks;
    /** Something was said since the game started: removing everything must be said too. */
    private static boolean once;
    /** A place of weapon was said: going back to the usual one must be said too. */
    private static boolean armed;

    // ------------------------------------------------------------------ the player's own

    static BodyLook mine() {
        return mine;
    }

    /** Designs made by the player, by slot. */
    static Map<Integer, Design> designs() {
        return designs;
    }

    private static String key() {
        return account == null ? "" : account.toString();
    }

    static List<Lock> beard() {
        return beard;
    }

    /** Look of the base form, and of the forms that have none. A new object each time: this is how the drawing knows that it changed. */
    static void wear(BodyLook look) {
        if (account == null) return;
        base = look.copy();
        if (base.plain()) Settings.get().body.bodyLooks.remove(key());
        else Settings.get().body.bodyLooks.put(key(), base);
        choose();
    }

    static BodyLook base() {
        return base;
    }

    private static Map<String, BodyLook> forms() {
        return Settings.get().body.bodyForms.getOrDefault(key(), Map.of());
    }

    /** Look of this form only, or null. */
    static BodyLook own(String form) {
        return forms().get(LookChoice.key(form));
    }

    /** Null: the form takes the look of the base form again. */
    static void own(String form, BodyLook look) {
        if (account == null) return;
        Map<String, BodyLook> forms = Settings.get().body.bodyForms.computeIfAbsent(key(), id -> new HashMap<>());
        if (look == null) forms.remove(LookChoice.key(form));
        else if (forms.size() < BodySettings.FORMS || forms.containsKey(LookChoice.key(form))) forms.put(LookChoice.key(form), look.copy());
        choose();
    }

    private static void choose() {
        BodyLook now = LookChoice.of(held, forms(), form, stack, base);
        if (now == mine) return;
        mine = now;
        contents = null;
    }

    /** A form preset starts: its look is worn until the next transformation. Null for a preset without a look. */
    public static void preset(String text) {
        held = BodySettings.look(text);
        choose();
    }

    /** An outfit preset is put on; null for one without a look: nothing changes. */
    public static void outfit(String text) {
        BodyLook look = BodySettings.look(text);
        if (look == null || account == null || look.same(base)) return;
        // A look that no preset keeps is not lost.
        String now = BodySettings.text(base.bytes());
        if (!base.plain() && Wardrobe.presets().stream().noneMatch(preset -> now.equals(preset.body))) Settings.get().body.bodyBefore.put(key(), base);
        wear(look);
    }

    /** Look of the base form, for a preset. */
    public static String text() {
        return BodySettings.text(base.bytes());
    }

    /** Everything at once, for a character slot: the look of the base form, its own designs and its own beard. */
    public static String whole() {
        return BodyPack.write(base, designs, beard);
    }

    /** A whole look with nothing in it: no tattoo, no beard, the usual size. */
    public static String nothing() {
        return BodyPack.write(new BodyLook(), Map.of(), List.of());
    }

    /** Puts a whole look on. Designs already there are used again, the others take a free slot. False for a damaged text. */
    public static boolean wearWhole(String text) {
        BodyPack pack = BodyPack.read(text);
        if (pack == null || account == null) return false;
        Map<Integer, Design> all = new TreeMap<>(designs);
        BodyLook look = pack.into(all);
        for (Map.Entry<Integer, Design> entry : all.entrySet()) if (!designs.containsKey(entry.getKey())) keep(entry.getKey(), entry.getValue());
        if (!pack.beard().isEmpty()) grow(pack.beard());
        wear(look);
        return true;
    }

    /** Read once: the same look is drawn on every frame by the character slots. */
    private static final Map<String, BodyPack> PACKS = new HashMap<>();

    /** Shows a whole look on the character, on this screen only; null to stop. */
    public static void tryWhole(String text) {
        if (PACKS.size() > 64) PACKS.clear();
        BodyPack pack = text == null ? null : PACKS.computeIfAbsent(text, BodyPack::read);
        shown = pack == null ? null : pack.look();
        triedDesigns = pack == null ? null : pack.designs();
        tried = pack == null || pack.beard().isEmpty() ? null : pack.beard();
    }

    /** True when there is a look worth keeping in a preset. */
    public static boolean worn() {
        return !base.plain();
    }

    static BodyLook before() {
        return Settings.get().body.bodyBefore.get(key());
    }

    /** The look replaced by an outfit preset comes back. */
    static void back() {
        BodyLook before = Settings.get().body.bodyBefore.remove(key());
        if (before != null) wear(before);
    }

    /** Look being changed in the page, shown in the place of the one that is worn; null outside of it. */
    static void show(BodyLook look) {
        shown = look == null ? null : look.copy();
    }

    /** The form of the player changed by itself: the look of the last form preset has had its time. */
    private static void follow() {
        if (held == null && forms().isEmpty()) return;
        String[] now = Forms.now();
        if (now == null || now[0].equals(form) && now[1].equals(stack)) return;
        form = now[0];
        stack = now[1];
        if (!Forms.busy()) held = null;
        choose();
    }

    /** Keeps a design; null or an empty one frees its slot. */
    static void keep(int slot, Design design) {
        if (account == null) return;
        Map<Integer, Design> all = new TreeMap<>(designs);
        if (design == null || design.empty()) all.remove(slot);
        else all.put(slot, design.copy().settle());
        designs = Collections.unmodifiableMap(all);
        contents = null;
        if (all.isEmpty()) Settings.get().body.bodyDrawings.remove(key());
        else Settings.get().body.bodyDrawings.put(key(), BodySettings.text(Design.write(all)));
    }

    /** Beard being made in its page, shown in the place of the one that is kept; null outside of it. */
    static void tried(List<Lock> locks) {
        tried = locks == null ? null : List.copyOf(locks);
    }

    static void grow(List<Lock> locks) {
        if (account == null) return;
        beard = List.copyOf(locks.subList(0, Math.min(Lock.MOST, locks.size())));
        contents = null;
        if (beard.isEmpty()) Settings.get().body.bodyBeards.remove(key());
        else Settings.get().body.bodyBeards.put(key(), BodySettings.text(Lock.write(beard)));
    }

    private static void account(Player me) {
        account = me.getUUID();
        BodySettings s = Settings.get().body;
        base = s.bodyLooks.getOrDefault(key(), NOTHING);
        held = null;
        form = stack = "";
        choose();
        Map<Integer, Design> kept = BodySettings.designs(s.bodyDrawings.get(key()));
        designs = kept == null ? Map.of() : Collections.unmodifiableMap(kept);
        List<Lock> locks = BodySettings.locks(s.bodyBeards.get(key()));
        beard = locks == null ? List.of() : List.copyOf(locks);
        contents = null;
    }

    // ------------------------------------------------------------------ read while drawing

    /** What this player wears, null for nothing to change. */
    static BodyLook of(Player player) {
        Player real = MenuTwin.real(player);
        if (real == null) return null;
        if (real == Minecraft.getInstance().player) {
            BodyLook own = shown != null ? shown : mine;
            return own.plain() ? null : own;
        }
        int others = Settings.get().body.bodyOthers;
        if (others == BodySettings.NOTHING) return null;
        Other other = HEARD.get(real.getUUID());
        if (other == null || other.look == null || other.look.plain() || !Skins.speaks(real) || muted(real.getUUID())) return null;
        return other.look;
    }

    /** Where this player carries their weapon (WeaponPlace). */
    public static int weapon(Player player) {
        BodyLook look = of(player);
        return look == null ? 0 : look.weapon;
    }

    /** Designs made by this player; none when they are not to be seen. */
    static Map<Integer, Design> designs(Player player) {
        Player real = MenuTwin.real(player);
        if (real == Minecraft.getInstance().player) return triedDesigns != null ? triedDesigns : designs;
        Other other = Settings.get().body.bodyOthers == BodySettings.ALL ? HEARD.get(real.getUUID()) : null;
        return other == null ? NONE : other.designs;
    }

    private static final Map<Integer, Design> NONE = Map.of();

    /** Locks of the beard made by this player. */
    static List<Lock> beard(Player player) {
        Player real = MenuTwin.real(player);
        if (real == Minecraft.getInstance().player) return tried != null ? tried : beard;
        Other other = HEARD.get(real.getUUID());
        return other == null ? List.of() : other.beard;
    }

    static boolean muted(UUID id) {
        Map<String, String> muted = Settings.get().body.bodyMuted;
        return !muted.isEmpty() && muted.containsKey(id.toString());
    }

    /** True when this player said something, shown or not. */
    static boolean known(UUID id) {
        Other other = HEARD.get(id);
        return other != null && other.look != null && !other.look.plain();
    }

    // ------------------------------------------------------------------ messages

    /** True when the other players must know that there is something to see. */
    public static boolean speaks() {
        return !mine.plain();
    }

    /** A code of this player, as the server passes it on. */
    public static void heard(Player player, int code) {
        if (player == Minecraft.getInstance().player) {
            COURIER.heard(code);
            return;
        }
        Other other = HEARD.get(player.getUUID());
        if (other == null) {
            if (code == 0) return;
            HEARD.put(player.getUUID(), other = new Other());
        }
        if (!other.ear.hear(code)) return;
        BodyLook read = BodyLook.read(other.ear.content(Courier.LOOK));
        if (read != null) {
            read.weapon = Math.min(WeaponPlace.COUNT - 1, Design.weapon(other.ear.content(Courier.MORE)));
            other.look = read;
        }
        Map<Integer, Design> drawn = Design.read(other.ear.content(Courier.DRAWING), other.ear.content(Courier.MORE));
        if (drawn != null) other.designs = drawn;
        List<Lock> locks = Lock.read(other.ear.content(Courier.BEARD));
        if (locks != null) other.beard = List.copyOf(locks);
    }

    /** Piece of message to say when nothing else is said (Looks), or null. */
    public static int[] next() {
        return COURIER.next();
    }

    public static void said() {
        COURIER.said(ticks);
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        ticks++;
        if (!mc.player.getUUID().equals(account)) account(mc.player);
        if (link != mc.getConnection()) {
            link = mc.getConnection();
            SERVED.clear();
            COURIER.restart(ticks);
        }
        follow();
        once |= speaks();
        if (!once) return;
        if (contents == null) {
            Map<Integer, Design> worn = new TreeMap<>(designs);
            worn.keySet().retainAll(mine.designs());
            byte[][] parts = Design.mail(worn, LongMail.MOST);
            armed |= mine.weapon != 0;
            if (armed) parts[1] = Design.with(parts[1], mine.weapon);
            contents = new byte[][]{mine.said(), parts[0], mine.beard == Beard.OWN ? Lock.write(beard) : null, parts[1]};
        }
        COURIER.want(contents, ticks);
        if (ticks % 20 == 0) {
            SERVED.removeIf(id -> mc.getConnection().getPlayerInfo(id) == null && mc.level.getPlayerByUUID(id) == null);
            for (AbstractClientPlayer other : mc.level.players()) if (other != mc.player && SERVED.add(other.getUUID())) COURIER.newcomer();
        }
        if (COURIER.tick(ticks)) Looks.slower();
    }
}
