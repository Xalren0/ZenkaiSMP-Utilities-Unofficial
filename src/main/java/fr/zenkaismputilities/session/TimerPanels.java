package fr.zenkaismputilities.session;

import fr.zenkaismputilities.combat.FightLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Ui;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** One small panel per activity, with the time left. All off at first; each is an interface element that the editor moves alone. */
public final class TimerPanels {
    private TimerPanels() {}

    /** key: the wait it shows (Session.Wait). id: its interface element, and its name in the settings. */
    public record Kind(String key, String id, Supplier<String> name, String icon) {}

    public static final List<Kind> ALL = List.of(
            new Kind(FightLogic.MONEY, "timer_money", () -> "Money Tournament", "minecraft:gold_ingot"),
            new Kind(Session.RIFT, "timer_rift", () -> L.t("Time rift"), "minecraft:clock"),
            new Kind(FightLogic.MENTAL, "timer_mental", () -> "Mental Training", "minecraft:ender_eye"),
            new Kind(FightLogic.CHRISTMAS, "timer_christmas", () -> L.t("Christmas"), "minecraft:snowball"),
            new Kind(Session.BALLS, "timer_balls", () -> "Dragon Balls", "minecraft:honeycomb"));

    private static final int TALL = 18, GAP = 2, ICON = 16, MIN = 104, READY = 0xFFB0D78C;

    private record Shown(ItemStack icon, String name, String time, int color, int width) {}

    /** Prepared once per second. */
    private static Map<String, Shown> shown = Map.of();

    public static void register(RegisterGuiOverlaysEvent event) {
        for (Kind kind : ALL) event.registerAboveAll(kind.id, (gui, g, partialTick, w, h) -> draw(kind, gui, g, w, h));
    }

    public static boolean on(Kind kind) {
        return Settings.get().session.timerPanels.contains(kind.id);
    }

    public static void toggle(Kind kind) {
        List<String> chosen = Settings.get().session.timerPanels;
        if (!chosen.remove(kind.id)) chosen.add(kind.id);
    }

    /** Place on the screen before any move: one under the other, on the left. */
    public static double[] place(Kind kind, int w, int h) {
        Shown panel = shown.get(kind.id);
        return new double[]{4, h * 0.55 + ALL.indexOf(kind) * (TALL + GAP), panel == null ? MIN : panel.width, TALL};
    }

    static void forget() {
        shown = Map.of();
    }

    static void refresh(long now) {
        if (Settings.get().session.timerPanels.isEmpty()) {
            shown = Map.of();
            return;
        }
        Map<String, Shown> fresh = new HashMap<>();
        for (Session.Wait wait : Session.waits(now)) for (Kind kind : ALL) {
            if (!kind.key.equals(wait.key()) || !on(kind)) continue;
            boolean ready = wait.ready(now);
            String name = kind.name.get(), time = ready ? L.t("Ready") : SessionLogic.time(wait.at() - now);
            fresh.put(kind.id, new Shown(new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(kind.icon))), name, time,
                    ready ? READY : Ui.TEXT, Math.max(MIN, ICON + Ui.width(name) + Ui.width(time) + 18)));
        }
        shown = fresh;
    }

    private static void draw(Kind kind, ForgeGui gui, GuiGraphics g, int w, int h) {
        Shown panel = shown.get(kind.id);
        Minecraft mc = gui.getMinecraft();
        if (panel == null || mc.options.hideGui || gui.getDebugOverlay().showDebugScreen()) return;
        double[] place = place(kind, w, h);
        int x = (int) place[0], y = (int) place[1];
        boolean ours = HudEraser.beginOwn();
        g.fill(x, y, x + panel.width, y + TALL, 0x90101014);
        g.fill(x, y, x + 2, y + TALL, Ui.ORANGE);
        g.renderItem(panel.icon, x + 4, y + 1);
        Ui.draw(g, panel.name, x + ICON + 7, y + 5, Ui.LABEL);
        Ui.draw(g, panel.time, x + panel.width - 5 - Ui.width(panel.time), y + 5, panel.color);
        HudEraser.endOwn(ours);
    }
}
