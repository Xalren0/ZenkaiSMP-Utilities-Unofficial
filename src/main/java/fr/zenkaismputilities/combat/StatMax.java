package fr.zenkaismputilities.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Character menu: while Shift is held, a red + on each stat that can go up, whatever the multiplier. A click on it raises the stat as far
 * as the TP and the cap allow. It asks for what the + of the menu asks for, one step after the other, and waits for each answer.
 */
public final class StatMax {
    private StatMax() {}

    private static final String DMZ = "com.dragonminez.", SCREEN = DMZ + "client.gui.character.CharacterStatsScreen";
    private static final String[] STATS = {"STR", "SKP", "RES", "VIT", "PWR", "ENE"};
    /** In the units of that menu: the + of the multiplier is under the six others. */
    private static final int ABOVE = 75, ROW = 12, W = 14, H = 11, ART = 10;
    /** Ticks without an answer before giving up. */
    private static final int PATIENCE = 60;
    /** Silence after which the lots on their way are forgotten, and lots sent per tick. */
    private static final int SILENCE = 15, PER_TICK = 3;
    /** Level and TP once the lots on their way are given, and how many lots that is. */
    private static int planned, sent;
    private static double left;

    private static final boolean[] usable = new boolean[STATS.length];
    private static boolean broken;
    /** Stat going up, -1 for none, and the total when the last step was asked. */
    private static int stat = -1, total, waited;
    /** When the stat started to go up, and the TP, the level and the room in the stat at that moment. */
    private static long since;
    private static double startPoints;
    private static int startTotal, startRoom, room;
    /** The server answered nothing to an amount the menu does not have: only its own steps until the game closes. */
    private static boolean steps;
    /** Menu whose multiplier follows the lots, and the one the player had chosen. */
    private static Screen shownOn;
    private static int chosen;

    private static boolean on(Screen screen) {
        return !broken && Settings.get().combat.statMax && screen != null && screen.getClass().getName().equals(SCREEN);
    }

    private static void broke(Throwable why) {
        broken = true;
        end();
        ZenkaiSMPUtilities.LOGGER.warn("Stats of DragonMineZ unreadable", why);
    }

    private static void end() {
        stat = -1;
        if (shownOn != null) try {
            Reflect.set(shownOn, "tpMultiplier", chosen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Multiplier of DragonMineZ not put back", e);
        }
        shownOn = null;
    }

    /** The multiplier of the menu shows the size of the lots on their way. */
    private static void show(Screen screen, int step) throws ReflectiveOperationException {
        if (shownOn == null) {
            shownOn = screen;
            chosen = (int) Reflect.get(screen, "tpMultiplier");
        }
        Reflect.set(screen, "tpMultiplier", StatLogic.shown(step));
    }

    private static int room(Object sheet) throws ReflectiveOperationException {
        return (int) Reflect.method(sheet.getClass(), "getMaxAllowedIncreaseForStat", String.class, int.class)
                .invoke(sheet, STATS[stat], Integer.MAX_VALUE);
    }

    private static String progress() {
        double done = StatLogic.progress(startPoints, left, startRoom, room);
        int wait = StatLogic.left(done, System.currentTimeMillis() - since);
        String text = L.t("%s: +%s points, %s%%").formatted(STATS[stat], String.format("%,d", Math.max(0, total - startTotal)), (int) (done * 100));
        return wait < 0 ? text : text + "\n" + L.t("About %s s left. Closing this menu stops it.").formatted(wait);
    }

    private static Object sheet() throws ReflectiveOperationException {
        var me = Minecraft.getInstance().player;
        return me == null ? null : Reflect.stats(me);
    }

    private static int total(Object sheet) throws ReflectiveOperationException {
        return (int) Reflect.call(Reflect.call(sheet, "getStats"), "getTotalStats");
    }

    private static float points(Object sheet) throws ReflectiveOperationException {
        return (float) Reflect.call(Reflect.call(sheet, "getResources"), "getTrainingPoints");
    }

    private static int pending(Object sheet) throws ReflectiveOperationException {
        return (int) Reflect.call(Reflect.call(sheet, "getResources"), "getPendingAttributePoints");
    }

    private static int cost(Object sheet, int at) throws ReflectiveOperationException {
        return (int) Reflect.method(sheet.getClass(), "getSingleStatCost", int.class).invoke(sheet, at);
    }

    private static boolean possible(Object sheet, int which) throws ReflectiveOperationException {
        int allowed = (int) Reflect.method(sheet.getClass(), "getMaxAllowedIncreaseForStat", String.class, int.class)
                .invoke(sheet, STATS[which], 1);
        return StatLogic.possible(allowed, pending(sheet), points(sheet), cost(sheet, total(sheet)));
    }

    /** The + of the multiplier, always there once the character is known: the others are placed from it. Null during an animation. */
    private static AbstractWidget anchor(Screen screen) throws ReflectiveOperationException {
        return (boolean) Reflect.call(screen, "isNotAnimating") ? (AbstractWidget) Reflect.get(screen, "multiplierButton") : null;
    }

    private static int over(Screen screen, AbstractWidget anchor, double mx, double my) throws ReflectiveOperationException {
        float scale = (float) Reflect.call(screen, "getUiScale");
        double x = mx / scale - anchor.getX(), y = my / scale - (anchor.getY() - ABOVE);
        if (x < 0 || x >= W || y < 0 || y >= ROW * STATS.length || y % ROW >= H) return -1;
        return (int) (y / ROW);
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!Screen.hasShiftDown() && stat < 0 || !on(screen)) return;
        try {
            Object sheet = sheet();
            AbstractWidget anchor = sheet == null ? null : anchor(screen);
            if (anchor == null) return;
            int hover = over(screen, anchor, event.getMouseX(), event.getMouseY());
            ResourceLocation art = (ResourceLocation) Reflect.get(anchor, "texture");
            GuiGraphics g = event.getGuiGraphics();
            PoseStack pose = g.pose();
            float scale = (float) Reflect.call(screen, "getUiScale");
            pose.pushPose();
            pose.scale(scale, scale, 1);
            pose.translate(0, 0, 200);
            for (int i = 0; i < STATS.length; i++) {
                usable[i] = possible(sheet, i);
                if (i == stat || stat < 0 && usable[i]) draw(g, art, anchor.getX(), anchor.getY() - ABOVE + i * ROW, i == hover || i == stat);
            }
            pose.popPose();
            if (stat >= 0) g.renderTooltip(Ui.font(), Ui.font().split(Ui.text(progress()), 190), event.getMouseX(), event.getMouseY());
            else if (hover >= 0 && usable[hover]) g.renderTooltip(Ui.font(), Ui.font().split(Ui.text(L.t(
                    "%s to the max: a click spends your TP on it, until they run out or the stat is full.").formatted(STATS[hover])), 190),
                    event.getMouseX(), event.getMouseY());
        } catch (ReflectiveOperationException | RuntimeException e) {
            broke(e);
        }
    }

    /** The + of the menu in red: it beats, with a glow behind it. */
    private static void draw(GuiGraphics g, ResourceLocation art, int x, int y, boolean lit) {
        float beat = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() % 700 / 700.0 * Math.PI * 2));
        int glow = (int) ((lit ? 110 : 50) + 70 * beat) << 24 | 0xFF2020;
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x + ART / 2f, y + ART / 2f, 0);
        float size = (lit ? 1.25f : 1.08f) + 0.14f * beat;
        pose.scale(size, size, 1);
        pose.translate(-ART / 2f, -ART / 2f, 0);
        g.fill(-1, 1, ART + 1, ART - 1, glow);
        g.fill(1, -1, ART - 1, ART + 1, glow);
        g.setColor(1, 0.28f + 0.22f * beat, 0.28f, 1);
        g.blit(art, 0, 0, 0, lit ? ART : 0, ART, ART);
        g.setColor(1, 1, 1, 1);
        pose.popPose();
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 || !Screen.hasShiftDown() || !on(event.getScreen())) return;
        try {
            Object sheet = sheet();
            AbstractWidget anchor = sheet == null ? null : anchor(event.getScreen());
            int at = anchor == null ? -1 : over(event.getScreen(), anchor, event.getMouseX(), event.getMouseY());
            if (at < 0) return;
            // Even with nothing to do: the normal + underneath must not take this click.
            event.setCanceled(true);
            if (stat >= 0 || !possible(sheet, at)) return;
            Sfx.click();
            stat = at;
            waited = 0;
            total = startTotal = total(sheet);
            read(sheet);
            since = System.currentTimeMillis();
            startPoints = left;
            startRoom = room = room(sheet);
            ask(event.getScreen(), sheet);
        } catch (ReflectiveOperationException | RuntimeException e) {
            broke(e);
        }
    }

    /** One lot, counted as done without waiting for the answer: one lot per answer took minutes at a high level. */
    private static void ask(Screen screen, Object sheet) throws ReflectiveOperationException {
        int step = StatLogic.step(left, planned, steps, cost -> (int) Reflect.method(sheet.getClass(), "getSingleStatCost", int.class).invoke(sheet, cost));
        show(screen, step);
        Class<?> type = Class.forName(DMZ + "common.network.C2S.IncreaseStatC2S$StatType");
        Object which = Reflect.field(type, STATS[stat]).get(null);
        Object message = Class.forName(DMZ + "common.network.C2S.IncreaseStatC2S").getConstructor(type, int.class).newInstance(which, step);
        Reflect.method(Class.forName(DMZ + "common.network.NetworkHandler"), "sendToServer", Object.class).invoke(null, message);
        left -= (double) step * cost(sheet, planned);
        planned += step;
        sent++;
    }

    /** Starts again from what the server really gave. */
    private static void read(Object sheet) throws ReflectiveOperationException {
        planned = total(sheet);
        left = points(sheet);
        sent = 0;
    }

    /** The next lots, a few ahead of the answers of the server. Closing the menu stops it. */
    public static void tick(Minecraft mc) {
        if (stat < 0) return;
        if (!on(mc.screen)) {
            end();
            return;
        }
        try {
            Object sheet = sheet();
            if (sheet == null) {
                end();
                return;
            }
            int now = total(sheet);
            waited = now > total ? 0 : waited + 1;
            total = now;
            if (waited > PATIENCE) {
                end();
                return;
            }
            if (waited == SILENCE * 2 && now == startTotal) steps = true;
            // All answered, or the last lots were only given in part.
            if (now >= planned || waited > 0 && waited % SILENCE == 0) {
                read(sheet);
                if (!possible(sheet, stat)) {
                    end();
                    return;
                }
            }
            room = room(sheet);
            for (int i = 0; i < PER_TICK; i++) {
                if (sent > 0 && !StatLogic.ahead(sent, planned - now, room, left, cost(sheet, planned), pending(sheet))) return;
                ask(mc.screen, sheet);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            broke(e);
        }
    }
}
