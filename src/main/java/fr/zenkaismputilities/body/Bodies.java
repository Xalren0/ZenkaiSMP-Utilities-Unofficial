package fr.zenkaismputilities.body;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.wardrobe.Looks;
import fr.zenkaismputilities.wardrobe.LongMail;
import fr.zenkaismputilities.wardrobe.Skins;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;

/** Look of each player: the one chosen here, and those received from the other players of the mod through the skin parts (Looks). */
public final class Bodies {
    private Bodies() {}

    private static final int HEARD_MAX = 256;
    private static final BodyLook NOTHING = new BodyLook();
    private static final byte[] BLANK = new byte[Drawing.BYTES];

    /** What a player said. */
    private static final class Other {
        private final LongMail.Ear ear = new LongMail.Ear();
        private BodyLook look;
        private byte[] drawing;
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
    private static String form = "", stack = "";
    private static byte[] drawing = BLANK;
    private static List<Lock> beard = List.of();
    /** Said to the others: made again on a change only. */
    private static byte[][] contents;
    private static UUID account;
    private static Object link;
    private static long ticks;
    /** Something was said since the game started: removing everything must be said too. */
    private static boolean once;

    // ------------------------------------------------------------------ the player's own

    static BodyLook mine() {
        return mine;
    }

    static byte[] drawing() {
        return drawing;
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

    static void draw(byte[] points) {
        if (account == null) return;
        drawing = points.clone();
        contents = null;
        if (Drawing.empty(drawing)) Settings.get().body.bodyDrawings.remove(key());
        else Settings.get().body.bodyDrawings.put(key(), BodySettings.text(drawing));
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
        byte[] points = BodySettings.points(s.bodyDrawings.get(key()));
        drawing = points == null ? BLANK : points;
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

    /** Drawing made by this player; empty when it is not to be seen. */
    static byte[] drawing(Player player) {
        Player real = MenuTwin.real(player);
        if (real == Minecraft.getInstance().player) return drawing;
        Other other = Settings.get().body.bodyOthers == BodySettings.ALL ? HEARD.get(real.getUUID()) : null;
        return other == null || other.drawing == null ? BLANK : other.drawing;
    }

    /** Locks of the beard made by this player. */
    static List<Lock> beard(Player player) {
        Player real = MenuTwin.real(player);
        if (real == Minecraft.getInstance().player) return beard;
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
        if (read != null) other.look = read;
        byte[] drawn = Drawing.unpack(other.ear.content(Courier.DRAWING));
        if (drawn != null) other.drawing = drawn;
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
        if (contents == null) contents = new byte[][]{mine.bytes(), mine.draws() && !Drawing.empty(drawing) ? Drawing.pack(drawing) : null,
                mine.beard == Beard.OWN ? Lock.write(beard) : null};
        COURIER.want(contents, ticks);
        if (ticks % 20 == 0) {
            SERVED.removeIf(id -> mc.getConnection().getPlayerInfo(id) == null && mc.level.getPlayerByUUID(id) == null);
            for (AbstractClientPlayer other : mc.level.players()) if (other != mc.player && SERVED.add(other.getUUID())) COURIER.newcomer();
        }
        if (COURIER.tick(ticks)) Looks.slower();
    }
}
