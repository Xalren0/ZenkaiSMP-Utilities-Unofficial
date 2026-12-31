package fr.zenkaismputilities.spell;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudAlpha;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wheel.WheelScreen;
import fr.zenkaismputilities.wheel.WheelSkin;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * Technique wheel: hold a key, a small mouse gesture, and the technique placed in that slot fires. It is not a screen, so the player goes
 * on fighting and moving. Nothing is sent from here: DragonMineZ only believes the key of the slot is held, and keeps all its checks.
 */
public final class SpellWheel {
    private SpellWheel() {}

    private static final String DMZ = "com.dragonminez.common.stats.";
    private static final int INNER = 27, OUTER = 84;
    /** Outside the quick gesture, the pointer travels over the whole wheel: drawing units for a full gesture. */
    private static final int TRAVEL = 60;

    /** An equipped technique. lines: its name, on one or two lines. */
    public static final class Spell {
        final int slot, own;
        final String id;
        final String name;
        final List<String> lines;
        int synced;
        long syncedAt;

        public Spell(int slot, String id, String name, int color) {
            this.slot = slot;
            this.id = id;
            own = color & 0xFFFFFF;
            this.name = name;
            lines = lines(name);
        }

        /** Colour chosen for this technique, otherwise that of the wheel, otherwise its own. */
        int color(Settings s, Theme.Look look, double angle) {
            Integer mine = id.isEmpty() ? null : s.spellColors.get(id);
            return mine != null ? visible(mine) : look != null ? WheelSkin.bright(s.spellStyle, look, angle) : own;
        }

        /** The server only sends the remaining time now and then: in between, it is counted here. */
        double left(long now) {
            return synced <= 0 ? 0 : Math.max(0, synced / 20.0 - (now - syncedAt) / 1000.0);
        }
    }

    private enum Phase { IDLE, AIM, ARMED, CAST, DONE }

    private static boolean searched, broken, hooked;
    private static Method status, created, techniques, equipped, unlocked, name, cooldowns, cooldown, color;
    private static Class<?> ki, strike;
    private static Field charging;

    private static Phase phase = Phase.IDLE;
    private static List<Spell> spells = List.of();
    private static double x, y;
    private static int aimed = -1;
    private static long openedAt, castAt, movedAt;
    /** Slot whose key is held for DragonMineZ, -1 when none. */
    private static int pressed = -1;
    private static int polls;
    private static String note = "";
    /** Held key: its own, or the shortcut one when the player came from there with the wheel. */
    private static KeyMapping key = ClientEvents.SPELLS;
    /** Left click still held, when the wheel is played with a click. */
    private static boolean clicking, muted;

    private static List<String> lines(String name) {
        int middle = name.length() / 2, cut = -1;
        for (int i = 0; i < name.length(); i++) {
            if (name.charAt(i) == ' ' && (cut < 0 || Math.abs(i - middle) < Math.abs(cut - middle))) cut = i;
        }
        return cut < 0 || name.length() < 9 ? List.of(name) : List.of(name.substring(0, cut), name.substring(cut + 1));
    }

    private static void search() {
        searched = true;
        try {
            Class<?> stats = Class.forName(DMZ + "StatsData"), data = Class.forName(DMZ + "techniques.TechniqueData");
            status = stats.getMethod("getStatus");
            created = status.getReturnType().getMethod("isHasCreatedCharacter");
            techniques = stats.getMethod("getTechniques");
            equipped = techniques.getReturnType().getMethod("getEquippedSlots");
            unlocked = techniques.getReturnType().getMethod("getUnlockedTechniques");
            name = data.getMethod("getName");
            cooldowns = stats.getMethod("getCooldowns");
            cooldown = cooldowns.getReturnType().getMethod("getCooldown", String.class);
            ki = Class.forName(DMZ + "techniques.KiAttackData");
            strike = Class.forName(DMZ + "techniques.StrikeAttackData");
            color = ki.getMethod("getColorExterior");
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
            return;
        }
        try {
            charging = Reflect.field(Class.forName("com.dragonminez.client.events.ClientStatsEvents"), "activeChargeSlot");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            charging = null;
        }
    }

    private static void fail(Throwable why) {
        broken = true;
        phase = Phase.IDLE;
        pressed = -1;
        ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ techniques unreadable, the spell wheel stays closed", why);
    }

    private static Object data(LocalPlayer player) throws ReflectiveOperationException {
        Object data = Reflect.stats(player);
        return data == null || !(boolean) created.invoke(status.invoke(data)) ? null : data;
    }

    private static List<Spell> read(LocalPlayer player) throws ReflectiveOperationException {
        return read(player, null);
    }

    /** The equipped techniques, or those of a preset. */
    private static List<Spell> read(LocalPlayer player, String[] preset) throws ReflectiveOperationException {
        List<Spell> list = new ArrayList<>();
        Object data = data(player);
        if (data == null) return list;
        Object mine = techniques.invoke(data);
        String[] ids = preset != null ? preset : (String[]) equipped.invoke(mine);
        Map<?, ?> known = (Map<?, ?>) unlocked.invoke(mine);
        for (int i = 0; i < ids.length && i < 8; i++) {
            Object technique = ids[i] == null || ids[i].isEmpty() ? null : known.get(ids[i]);
            if (technique == null) continue;
            String raw = (String) name.invoke(technique);
            String shown = raw.contains(".") ? Component.translatable(raw).getString() : raw;
            int tint = ki.isInstance(technique) ? visible((int) color.invoke(technique)) : strike.isInstance(technique) ? 0xFF7A3C : 0x45D6B8;
            list.add(new Spell(i, ids[i], shown, tint));
        }
        wait(data, list);
        return list;
    }

    /** Black ki would be invisible on the wheel. */
    private static int visible(int color) {
        int most = Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255));
        return most >= 110 ? color : Theme.mix(color, 0xFFFFFF, 0.45);
    }

    private static void wait(Object data, List<Spell> list) throws ReflectiveOperationException {
        Object all = cooldowns.invoke(data);
        long now = System.currentTimeMillis();
        for (Spell spell : list) {
            int left = (int) cooldown.invoke(all, "TechniqueCooldown_" + spell.id);
            if (left == spell.synced) continue;
            spell.synced = left;
            spell.syncedAt = now;
        }
    }

    /** On every frame: the wheel opens and closes with the key, without waiting for a tick. */
    public static void frame(Minecraft mc) {
        if (broken || phase == Phase.IDLE && ClientEvents.SPELLS.isUnbound()) return;
        LocalPlayer player = mc.player;
        if (phase == Phase.IDLE) key = ClientEvents.SPELLS;
        boolean held = ClientEvents.held(key), charging = keeps();
        long now = System.currentTimeMillis();
        if (player == null || mc.screen != null || !mc.isWindowActive() || player.isDeadOrDying() || player.isSpectator() || PhotoMode.active()) {
            // A key still held when a menu closes does not open the wheel.
            phase = held ? Phase.DONE : Phase.IDLE;
            pressed = -1;
            return;
        }
        switch (phase) {
            case IDLE -> {
                if (held) open(player, now);
            }
            case AIM, ARMED -> {
                if (held) {
                    // Choice made: the player aims and moves freely, the technique waits for the release or the click.
                    if (phase == Phase.AIM && !flick() && aimed >= 0 && now - movedAt > SpellLogic.REST_MS) phase = Phase.ARMED;
                    return;
                }
                if (!Settings.get().spellInstant && !Settings.get().spellClick && aimed >= 0) cast(aimed, now);
                else phase = Phase.IDLE;
            }
            case CAST -> {
                boolean late = polls == 0 && now - castAt > SpellLogic.WAIT_MS;
                if (late && !hooked) hint(L.t("DragonMineZ changed: the spell wheel cannot cast."));
                if (late || !charging && polls >= SpellLogic.POLLS) {
                    pressed = -1;
                    phase = held ? Phase.DONE : Phase.IDLE;
                }
            }
            case DONE -> {
                if (!held) phase = Phase.IDLE;
            }
        }
    }

    /** True when the technique fires during the gesture, without waiting for a release or a click. */
    private static boolean flick() {
        Settings s = Settings.get();
        return s.spellInstant && !s.spellClick;
    }

    /** Techniques currently equipped, for the screen of their colours. */
    static List<Spell> mine() {
        if (!searched) search();
        LocalPlayer player = Minecraft.getInstance().player;
        if (broken || player == null) return List.of();
        try {
            return read(player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return List.of();
        }
    }

    /** The 8 slots of the DragonMineZ menu, empty ones included; null when they are unreadable. */
    public static String[] slots() {
        if (!searched) search();
        LocalPlayer player = Minecraft.getInstance().player;
        if (broken || player == null) return null;
        try {
            Object data = data(player);
            if (data == null) return null;
            String[] ids = ((String[]) equipped.invoke(techniques.invoke(data))).clone();
            for (int i = 0; i < ids.length; i++) if (ids[i] == null) ids[i] = "";
            return ids.length < 8 ? null : ids;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** The techniques of a preset the player owns, to draw them. */
    static List<Spell> preview(List<String> ids) {
        if (!searched) search();
        LocalPlayer player = Minecraft.getInstance().player;
        if (broken || player == null) return List.of();
        try {
            return read(player, ids.toArray(new String[0]));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return List.of();
        }
    }

    /** Name of a technique the player owns, null otherwise. */
    static String title(String id) {
        List<Spell> found = preview(List.of(id));
        return found.isEmpty() ? null : found.get(0).name;
    }

    static boolean casting() {
        return phase == Phase.CAST || pressed >= 0;
    }

    /** What charges the technique: the click when the wheel is played with a click, otherwise the wheel key. */
    private static boolean keeps() {
        return Settings.get().spellClick ? clicking : ClientEvents.held(key);
    }

    /** For the mouse wheel of another wheel: this one only exists when the player gave it a key. */
    public static boolean available() {
        return !broken && !ClientEvents.SPELLS.isUnbound();
    }

    /** Opened with the mouse wheel from the shortcuts, whose key stays held. */
    public static void take(KeyMapping from) {
        key = from;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) open(mc.player, System.currentTimeMillis());
    }

    /** Mouse wheel while the wheel is open: to the shortcuts. */
    public static boolean scrolled(double delta) {
        if (phase != Phase.AIM) return false;
        phase = Phase.DONE;
        Minecraft.getInstance().setScreen(new WheelScreen(key, delta < 0 ? 0 : Settings.get().wheels.size() - 1));
        return true;
    }

    /** Left click: it chooses the slice instead of hitting. */
    @SubscribeEvent
    public static void onClick(InputEvent.MouseButton.Pre event) {
        // Right click: the choice starts again from the centre.
        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && event.getAction() == GLFW.GLFW_PRESS && phase == Phase.ARMED) {
            event.setCanceled(true);
            x = y = 0;
            aimed = -1;
            phase = Phase.AIM;
            return;
        }
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        if (event.getAction() == GLFW.GLFW_RELEASE) clicking = muted = false;
        else if ((phase == Phase.AIM || phase == Phase.ARMED) && Settings.get().spellClick && Minecraft.getInstance().screen == null) {
            event.setCanceled(true);
            muted = true;
            if (aimed < 0) return;
            clicking = true;
            cast(aimed, System.currentTimeMillis());
        }
    }

    private static void open(LocalPlayer player, long now) {
        if (!searched) search();
        if (broken) return;
        try {
            spells = read(player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
            return;
        }
        x = y = 0;
        aimed = -1;
        openedAt = movedAt = now;
        phase = Phase.AIM;
        note = spells.isEmpty() ? L.t("No technique in your slots")
                : !player.getMainHandItem().isEmpty() ? L.t("Empty your main hand") : "";
    }

    public static void tick(Minecraft mc) {
        if (phase != Phase.AIM && phase != Phase.ARMED || mc.player == null) return;
        try {
            Object data = data(mc.player);
            if (data != null) wait(data, spells);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** Mouse movement: true when the wheel keeps it. The camera goes back to the player as soon as the technique has fired. */
    public static boolean capture(Entity entity, double dx, double dy) {
        if (phase == Phase.CAST) return entity == Minecraft.getInstance().player && System.currentTimeMillis() - castAt < SpellLogic.AFTER_MS;
        if (phase != Phase.AIM || entity != Minecraft.getInstance().player) return false;
        Settings s = Settings.get();
        // A quiver of the hand does not prevent the choice.
        if (dx * dx + dy * dy > 0.25) movedAt = System.currentTimeMillis();
        x += dx;
        y += dy;
        // Without a limit, going back would require a long gesture.
        double length = Math.sqrt(x * x + y * y), most = s.spellFlick * 1.4;
        if (length > most) {
            x *= most / length;
            y *= most / length;
        }
        boolean flick = flick();
        aimed = SpellLogic.far(x, y, s.spellFlick * (flick ? 0.35 : (double) inner(s.spellStyle) / TRAVEL))
                ? SpellLogic.pick(x, y, spells.size()) : -1;
        if (flick && aimed >= 0 && SpellLogic.far(x, y, s.spellFlick)) cast(aimed, System.currentTimeMillis());
        return true;
    }

    private static void cast(int index, long now) {
        Spell spell = spells.get(index);
        if (spell.left(now) > 0.05) {
            // Not ready yet: the wheel stays open, the gesture starts again from the centre.
            x = y = 0;
            aimed = -1;
            if (!Settings.get().spellInstant && !Settings.get().spellClick) phase = Phase.IDLE;
            hint(L.t("%s: %s s left").formatted(String.join(" ", spell.lines), seconds(spell.left(now))));
            return;
        }
        aimed = index;
        pressed = spell.slot;
        polls = 0;
        castAt = now;
        phase = Phase.CAST;
    }

    /** Asked by DragonMineZ on every tick: true when the wheel holds the key of this slot. */
    public static boolean presses(KeyMapping key) {
        hooked = true;
        if (!holds(key)) return false;
        // Previous attack not finished: DragonMineZ would ignore this press, it waits for its turn.
        if (polls == 0 && busy()) return false;
        polls++;
        return SpellLogic.down(polls - 1, keeps());
    }

    /**
     * True for a technique set on left click, as long as the click given to a wheel is not released: DragonMineZ reads the mouse
     * directly, and would fire it as well.
     */
    public static boolean mutes(KeyMapping key) {
        return muted && SpellLogic.slot(key.getName()) >= 0 && key.matchesMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    public static void muteClick() {
        muted = true;
    }

    /** True when the wheel is firing this slot right now, whatever its real key. */
    public static boolean holds(KeyMapping key) {
        return pressed >= 0 && SpellLogic.slot(key.getName()) == pressed;
    }

    /** Slots 1 to 4 are cut when the key of the second bar (Ctrl) is held: not during a wheel gesture. */
    public static boolean ignoresBars() {
        return pressed >= 0 && pressed < 4;
    }

    private static boolean busy() {
        if (charging == null) return false;
        try {
            return charging.getInt(null) >= 0;
        } catch (ReflectiveOperationException e) {
            charging = null;
            return false;
        }
    }

    private static String seconds(double left) {
        return String.format(Locale.ROOT, "%.1f", left);
    }

    private static void hint(String text) {
        Minecraft.getInstance().gui.setOverlayMessage(Ui.text(text), false);
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        long now = System.currentTimeMillis();
        // After the gesture, the chosen slice fades in a flash.
        double fade = phase == Phase.AIM || phase == Phase.ARMED ? 1 : phase == Phase.CAST || now - castAt < 220 ? 1 - (now - castAt) / 220.0 : 0;
        Minecraft mc = Minecraft.getInstance();
        if (fade <= 0 || mc.screen != null || mc.player == null) return;
        Settings s = Settings.get();
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float unit = (float) (Math.max(0.7, Math.min(w / 480.0, h / 270.0)) * s.spellSize);
        boolean ours = HudEraser.beginOwn();
        HudAlpha.begin(g, s.spellOpacity * fade);
        g.pose().pushPose();
        g.pose().translate(w / 2f, h / 2f, 500);
        g.pose().scale(unit, unit, 1f);
        double open = phase == Phase.AIM ? Math.min(1, (now - openedAt) / 90.0) : 1;
        if (phase == Phase.ARMED) Ui.center(g, Settings.get().spellClick ? L.t("Aim, then click") : L.t("Aim, then let go"), 0, OUTER + 8,
                160, 0xFFFFFFFF);
        draw(g, spells, aimed, open, x / s.spellFlick, y / s.spellFlick, phase != Phase.AIM, now);
        if (!note.isEmpty() && phase != Phase.ARMED) Ui.center(g, note, 0, OUTER + 8, 160, 0xFFFFB070);
        g.pose().popPose();
        HudAlpha.end(g);
        g.flush();
        HudEraser.endOwn(ours);
    }

    /** Radius of the centre, where nothing is chosen. */
    private static int inner(int style) {
        return style == WheelSkin.CLASSIC ? INNER : WheelSkin.inner(style);
    }

    /** Around the origin. only: the chosen slice alone. dx, dy: the gesture, 1 when complete. */
    public static void draw(GuiGraphics g, List<Spell> list, int aimed, double open, double dx, double dy, boolean only, long now) {
        int count = list.size();
        float grow = (float) (0.8 + 0.2 * open);
        VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = g.pose().last().pose();
        Settings s = Settings.get();
        int style = s.spellStyle, inner = inner(style);
        boolean balls = style == WheelSkin.BALLS;
        Theme.Look look = WheelSkin.look(s.spellPaint);
        double slice = count == 0 ? 360 : 360.0 / count, gap = count < 2 ? 0 : style == WheelSkin.SERVER ? 2.5 : 1.3;
        if (!only) WheelSkin.disc(buffer, matrix, 0, 0, (inner - 3) * grow, 0x90101012, 0x50101012);
        for (int i = 0; i < count; i++) {
            if (only && i != aimed) continue;
            Spell spell = list.get(i);
            boolean ready = spell.left(now) <= 0.05, lit = i == aimed;
            double angle = Math.toRadians(i * slice);
            int own = spell.color(s, look, angle), color = ready ? own : 0x55555A;
            double from = i * slice - 90 - slice / 2 + gap, to = from + slice - 2 * gap;
            if (balls) {
                float bx = (float) Math.sin(angle) * WheelSkin.RING * grow, by = (float) -Math.cos(angle) * WheelSkin.RING * grow;
                float r = (WheelSkin.BALL + (lit ? 4 : 0)) * grow;
                if (!only) WheelSkin.sector(buffer, matrix, (inner - 1) * grow, (inner + 0.5f) * grow, from - gap, to + gap, 0xE0000000 | color);
                if (lit) WheelSkin.disc(buffer, matrix, bx, by, r + 11, 0xC0000000 | Theme.mix(color, 0xFFFFFF, 0.4) & 0xFFFFFF, color);
                WheelSkin.disc(buffer, matrix, bx, by, r + 1.5f, 0xFF161412, 0xFF161412);
                WheelSkin.disc(buffer, matrix, bx, by, r, 0xFF000000 | Theme.mix(color, 0, lit ? 0 : 0.25),
                        0xFF000000 | Theme.mix(color, 0, lit ? 0.28 : 0.6));
                WheelSkin.disc(buffer, matrix, bx - r * 0.42f, by - r * 0.48f, r * 0.30f, 0xB0FFFFFF, 0x10FFFFFF);
                continue;
            }
            boolean server = style == WheelSkin.SERVER;
            float edge = (OUTER + (lit ? 5 : 0)) * grow;
            int base = ready ? Theme.mix(server ? 0x1C1C21 : 0x14120F, color, lit ? (server ? 0.9 : 0.75) : 0.22) : 0x1B1B1D;
            WheelSkin.sector(buffer, matrix, (inner - (server && lit ? 2 : 0)) * grow, edge, from, to,
                    (lit ? 0xF0 : server ? 0xA0 : 0xB8) << 24 | base & 0xFFFFFF);
            WheelSkin.sector(buffer, matrix, edge, edge + (server ? 1.5f : 3), from, to, 0xFF000000 | color);
        }
        if (!only) {
            // The dot follows the mouse: at the edge of the disc, the technique fires. Without the quick gesture, it goes all the way
            // onto the slices.
            boolean flick = flick();
            double length = Math.sqrt(dx * dx + dy * dy), k = flick ? (inner - 6) * (length > 1 ? 1 / length : 1) : TRAVEL;
            WheelSkin.disc(buffer, matrix, (float) (dx * k), (float) (dy * k), 3.2f, 0xFFFFFFFF, 0xB0FFFFFF);
        }
        g.flush();
        if (balls) {
            for (int i = 0; i < count; i++) {
                if (only && i != aimed) continue;
                Spell spell = list.get(i);
                double angle = Math.toRadians(i * slice), left = spell.left(now);
                int bx = (int) Math.round(Math.sin(angle) * WheelSkin.RING * grow), by = (int) Math.round(-Math.cos(angle) * WheelSkin.RING * grow);
                if (left > 0.05) Ui.center(g, seconds(left), bx, by - 4, 30, 0xFFFFD200);
                Ui.center(g, spell.name, bx, by + WheelSkin.BALL + (i == aimed ? 5 : 1), 56, left > 0.05 ? 0xFF9A9A9E : 0xFFFFFFFF);
            }
            return;
        }
        int room = count > 6 ? 46 : 54;
        for (int i = 0; i < count; i++) {
            if (only && i != aimed) continue;
            Spell spell = list.get(i);
            double angle = Math.toRadians(i * slice - 90), left = spell.left(now), far = (inner + OUTER + 4) / 2.0 * grow;
            int cx = (int) Math.round(Math.cos(angle) * far), rows = spell.lines.size() + (left > 0.05 ? 1 : 0);
            int cy = (int) Math.round(Math.sin(angle) * far) - rows * 5 + 1;
            for (String line : spell.lines) {
                Ui.center(g, line, cx, cy, room, left > 0.05 ? 0xFF9A9A9E : 0xFFFFFFFF);
                cy += 10;
            }
            if (left > 0.05) Ui.center(g, seconds(left) + " s", cx, cy, room, 0xFFFFD200);
        }
    }
}
