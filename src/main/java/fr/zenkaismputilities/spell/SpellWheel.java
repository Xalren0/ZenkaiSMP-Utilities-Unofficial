package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudAlpha;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wheel.WheelScreen;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Technique wheel: hold a key, a small mouse gesture, and the technique placed in that slot fires. It is not a screen, so the player goes
 * on fighting and moving. Nothing is sent from here: DragonMineZ only believes the key of the slot is held, and keeps all its checks.
 */
public final class SpellWheel {
    private SpellWheel() {}

    /** After the gesture, the chosen slice fades in a flash. */
    private static final int FADE_MS = 220;

    private enum Phase { IDLE, AIM, ARMED, CAST, DONE }

    /** The mixin on the keys of DragonMineZ is in place. */
    private static boolean hooked;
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
    private static KeyMapping key = ModKeys.SPELLS;
    /** Left click still held, when the wheel is played with a click. */
    private static boolean clicking, muted;

    private static void fail(Throwable why) {
        SpellBook.fail(why);
        phase = Phase.IDLE;
        pressed = -1;
    }

    /** On every frame: the wheel opens and closes with the key, without waiting for a tick. */
    public static void frame(Minecraft mc) {
        if (SpellBook.broken() || phase == Phase.IDLE && ModKeys.SPELLS.isUnbound()) return;
        LocalPlayer player = mc.player;
        if (phase == Phase.IDLE) key = ModKeys.SPELLS;
        boolean held = ModKeys.held(key), charging = keeps();
        long now = System.currentTimeMillis();
        boolean free = mc.screen == null && mc.isWindowActive() && !PhotoMode.active();
        if (player == null || !free || player.isDeadOrDying() || player.isSpectator()) {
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
                if (!Settings.get().spell.spellInstant && !Settings.get().spell.spellClick && aimed >= 0) cast(aimed, now);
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
    static boolean flick() {
        Settings s = Settings.get();
        return s.spell.spellInstant && !s.spell.spellClick;
    }

    static boolean casting() {
        return phase == Phase.CAST || pressed >= 0;
    }

    /** What charges the technique: the click when the wheel is played with a click, otherwise the wheel key. */
    private static boolean keeps() {
        return Settings.get().spell.spellClick ? clicking : ModKeys.held(key);
    }

    /** For the mouse wheel of another wheel: this one only exists when the player gave it a key. */
    public static boolean available() {
        return !SpellBook.broken() && !ModKeys.SPELLS.isUnbound();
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
        Minecraft.getInstance().setScreen(new WheelScreen(key, delta < 0 ? 0 : Settings.get().wheel.wheels.size() - 1));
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
        else if ((phase == Phase.AIM || phase == Phase.ARMED) && Settings.get().spell.spellClick
                && Minecraft.getInstance().screen == null) {
            event.setCanceled(true);
            muted = true;
            if (aimed < 0) return;
            clicking = true;
            cast(aimed, System.currentTimeMillis());
        }
    }

    private static void open(LocalPlayer player, long now) {
        SpellApi api = SpellBook.api();
        if (api == null) return;
        try {
            spells = api.read(player, null);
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
            if (SpellBook.api() != null) SpellBook.api().wait(mc.player, spells);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** Mouse movement: true when the wheel keeps it. The camera goes back to the player as soon as the technique has fired. */
    public static boolean capture(Entity entity, double dx, double dy) {
        if (phase == Phase.CAST) return entity == Minecraft.getInstance().player
                && System.currentTimeMillis() - castAt < SpellLogic.AFTER_MS;
        if (phase != Phase.AIM || entity != Minecraft.getInstance().player) return false;
        Settings s = Settings.get();
        // A quiver of the hand does not prevent the choice.
        if (dx * dx + dy * dy > 0.25) movedAt = System.currentTimeMillis();
        x += dx;
        y += dy;
        // Without a limit, going back would require a long gesture.
        double length = Math.sqrt(x * x + y * y), most = s.spell.spellFlick * 1.4;
        if (length > most) {
            x *= most / length;
            y *= most / length;
        }
        boolean flick = flick();
        double least = flick ? 0.35 : (double) SpellView.inner(s.spell.spellStyle) / SpellView.TRAVEL;
        aimed = SpellLogic.far(x, y, s.spell.spellFlick * least) ? SpellLogic.pick(x, y, spells.size()) : -1;
        if (flick && aimed >= 0 && SpellLogic.far(x, y, s.spell.spellFlick)) cast(aimed, System.currentTimeMillis());
        return true;
    }

    private static void cast(int index, long now) {
        Spell spell = spells.get(index);
        if (!spell.ready(now)) {
            // Not ready yet: the wheel stays open, the gesture starts again from the centre.
            x = y = 0;
            aimed = -1;
            if (!Settings.get().spell.spellInstant && !Settings.get().spell.spellClick) phase = Phase.IDLE;
            hint(L.t("%s: %s s left").formatted(String.join(" ", spell.lines), SpellView.seconds(spell.left(now))));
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
        if (polls == 0 && SpellBook.api() != null && SpellBook.api().busy()) return false;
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

    private static void hint(String text) {
        Minecraft.getInstance().gui.setOverlayMessage(Ui.text(text), false);
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        long now = System.currentTimeMillis();
        double fade = phase == Phase.AIM || phase == Phase.ARMED ? 1 : 1 - (now - castAt) / (double) FADE_MS;
        Minecraft mc = Minecraft.getInstance();
        if (fade <= 0 || mc.screen != null || mc.player == null) return;
        Settings s = Settings.get();
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float unit = (float) (Math.max(0.7, Math.min(w / 480.0, h / 270.0)) * s.spell.spellSize);
        boolean ours = HudEraser.beginOwn();
        HudAlpha.begin(g, s.spell.spellOpacity * fade);
        g.pose().pushPose();
        g.pose().translate(w / 2f, h / 2f, 500);
        g.pose().scale(unit, unit, 1f);
        double open = phase == Phase.AIM ? Math.min(1, (now - openedAt) / 90.0) : 1;
        SpellView.draw(g, spells, aimed, open, x / s.spell.spellFlick, y / s.spell.spellFlick, phase != Phase.AIM, now);
        int below = SpellView.OUTER + 8;
        if (phase == Phase.ARMED) Ui.center(g, s.spell.spellClick ? L.t("Aim, then click") : L.t("Aim, then let go"), 0, below, 160,
                0xFFFFFFFF);
        else if (!note.isEmpty()) Ui.center(g, note, 0, below, 160, 0xFFFFB070);
        g.pose().popPose();
        HudAlpha.end(g);
        g.flush();
        HudEraser.endOwn(ours);
    }
}
