package fr.zenkaismputilities.session;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** The dashboard, small, on the game screen. Off at first. It is an interface element like the others: the editor moves it. */
public final class SessionPanel {
    private SessionPanel() {}

    public static final String ELEMENT = "session";
    private static final int ROW = 11, PAD = 4, MIN = 96;
    private static final int GREEN = 0xFFB0D78C;

    private record Row(String label, String value, int color) {}

    /** Prepared once per second: the frame only draws them. */
    private static List<Row> rows = List.of();
    private static int width;

    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll(ELEMENT, SessionPanel::draw);
    }

    /** Place on the screen before any move: on the left, under the character of DragonMineZ. {x, y, width, height}. */
    public static double[] place(int w, int h) {
        return new double[]{4, h * 0.34, Math.max(MIN, width), PAD * 2 + Math.max(4, rows.size()) * ROW};
    }

    static void forget() {
        rows = List.of();
    }

    static void refresh(Minecraft mc, long now) {
        SessionSettings s = Settings.get().session;
        if (!s.dashPanel) {
            rows = List.of();
            return;
        }
        List<Row> list = new ArrayList<>();
        if (s.dashTimers) for (Session.Wait wait : Session.waits(now)) {
            boolean ready = wait.ready(now);
            list.add(new Row(wait.name(), ready ? L.t("Ready") : SessionLogic.time(wait.at() - now), ready ? GREEN : Ui.TEXT));
        }
        if (s.dashMoney && Session.money.known()) list.add(earned(L.t("Money"), "$", Session.money, now));
        if (s.dashTp && Session.tp.known()) list.add(earned("TP", "", Session.tp, now));
        if (s.dashMastery) Session.forms.forEach((name, form) -> {
            long left = form.meter().before(form.cap(), now);
            // Full, or not trained at the moment: it would only take a line.
            if (left >= 0) list.add(new Row(name, SessionLogic.time(left), Ui.VALUE));
        });
        int widest = MIN;
        for (Row row : list) widest = Math.max(widest, Ui.width(row.label) + Ui.width(row.value) + 10 + PAD * 2);
        width = Math.min(widest, 190);
        rows = List.copyOf(list);
    }

    private static Row earned(String name, String sign, SessionLogic.Meter meter, long now) {
        double pace = meter.perHour(now);
        String total = "+" + sign + SessionLogic.amount(meter.gained);
        return new Row(name, pace > 0 ? total + "  " + L.t("%s/h").formatted(SessionLogic.amount(pace)) : total, Ui.VALUE);
    }

    private static void draw(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        if (rows.isEmpty() || gui.getMinecraft().options.hideGui || gui.getDebugOverlay().showDebugScreen()) return;
        double[] place = place(w, h);
        int x = (int) place[0], y = (int) place[1], tall = PAD * 2 + rows.size() * ROW - 2;
        boolean ours = HudEraser.beginOwn();
        g.fill(x, y, x + width, y + tall, 0x90101014);
        g.fill(x, y, x + 2, y + tall, Ui.ORANGE);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int line = y + PAD + i * ROW, value = Ui.width(row.value);
            Ui.fit(g, row.label, x + PAD + 2, line, width - value - PAD * 2 - 6, Ui.LABEL);
            Ui.draw(g, row.value, x + width - PAD - value, line, row.color);
        }
        HudEraser.endOwn(ours);
    }
}
