package fr.zenkaismputilities.session;

import fr.zenkaismputilities.combat.FightLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.travel.MoneyTrip;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;

/** Dashboard: on the left what comes next, on the right what the session earned. */
public final class SessionScreen extends ZScreen {
    private static final int HEAD = 20, FOOT = 24, ROW = 24, GAP = 6, GO = 34, CHART = 74;
    /** The chart shows the money or the TP; the choice stays until the game closes. */
    private static boolean chartTp;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");
    private List<Session.Wait> waits = List.of();
    private int x, y, w, h, top, left, right, columnL, columnR;
    private int ticks;

    public SessionScreen() {
        super(L.t("Dashboard"));
    }

    @Override
    protected void init() {
        w = Math.min(440, width - 16);
        h = Math.min(270, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        top = y + HEAD + 20;
        left = x + 8;
        columnL = (w - 16 - GAP) * 48 / 100;
        right = left + columnL + GAP;
        columnR = x + w - 8 - right;
        waits = Session.waits(System.currentTimeMillis());
        if (chart()) {
            int cy = chartY();
            button(x + w - 8 - 40, cy + 2, 40, () -> "TP", () -> chartTp = true).lit(() -> chartTp);
            int money = Math.max(40, Ui.width(L.t("Money")) + 10);
            button(x + w - 8 - 43 - money, cy + 2, money, () -> L.t("Money"), () -> chartTp = false).lit(() -> !chartTp);
        }
        for (int i = 0; i < waits.size() && i < rows(); i++) {
            Session.Wait wait = waits.get(i);
            if (wait.key() == null) continue;
            button(left + columnL - GO - 4, top + i * ROW + 3, GO, () -> L.t("Go"), () -> go(wait.key()))
                    .usable(() -> wait.key().equals(Session.RIFT) || wait.ready(System.currentTimeMillis())).tip(tip(wait.key()));
        }
        button(x + w - 24, y + 3, 16, () -> L.t("Close"), this::onClose).cross();
        SessionSettings s = Settings.get().session;
        int by = y + h - FOOT + 4, bx = left;
        bx = check(bx, by, L.t("On screen"), () -> s.dashPanel, () -> s.dashPanel = !s.dashPanel,
                L.t("Keeps a small panel on your screen while you play. The interface editor moves it."));
        bx = check(bx, by, L.t("Timers"), () -> s.dashTimers, () -> s.dashTimers = !s.dashTimers, null);
        bx = check(bx, by, L.t("Money"), () -> s.dashMoney, () -> s.dashMoney = !s.dashMoney, null);
        bx = check(bx, by, "TP", () -> s.dashTp, () -> s.dashTp = !s.dashTp, null);
        check(bx, by, L.t("Mastery"), () -> s.dashMastery, () -> s.dashMastery = !s.dashMastery, null);
        int back = Math.min(50, w / 8);
        button(x + w - 8 - back, by, back, () -> L.t("Back"), () -> open(ConfigScreen.back()));
        button(right + columnR - 60, y + HEAD + 2, 60, () -> L.t("Restart"), Session::restart)
                .tip(L.t("The session counts again from zero. Nothing changes in the game."));
    }

    private int rows() {
        return Math.max(1, ((chart() ? chartY() : y + h - FOOT) - 4 - top) / ROW);
    }

    /** On a small screen, the timers and the gains need all the room. */
    private boolean chart() {
        return y + h - FOOT - CHART - top >= 3 * ROW;
    }

    private int chartY() {
        return y + h - FOOT - CHART;
    }

    private Market.Button button(int bx, int by, int bw, Supplier<String> label, Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, 16, label, () -> {
            setFocused(null);
            action.run();
        }));
    }

    /** A check box of the panel; the next one starts after it. */
    private int check(int bx, int by, String label, BooleanSupplier on, Runnable flip, String tip) {
        int bw = Math.min(Ui.width(label) + 22, (w - 80) / 5);
        Market.Button button = button(bx, by, bw, () -> label, flip).check().lit(on);
        if (tip != null) button.tip(tip);
        return bx + bw + 3;
    }

    private static String tip(String key) {
        if (key.equals(FightLogic.MONEY)) return L.t("Teleports you to the NPC of the Money Tournament.");
        return key.equals(Session.RIFT) ? L.t("Teleports you to the time rifts.") : L.t("Opens the mental training.");
    }

    private void go(String key) {
        if (minecraft.player == null) return;
        onClose();
        if (key.equals(FightLogic.MONEY)) MoneyTrip.go();
        else if (key.equals(Session.RIFT)) MoneyTrip.goRift();
        else minecraft.player.connection.sendCommand(FightLogic.MENTAL);
    }

    @Override
    public void tick() {
        if (++ticks % 20 != 0) return;
        List<Session.Wait> fresh = Session.waits(System.currentTimeMillis());
        // Another order or another line: the buttons follow.
        boolean moved = fresh.size() != waits.size();
        for (int i = 0; !moved && i < fresh.size(); i++) moved = !fresh.get(i).name().equals(waits.get(i).name());
        waits = fresh;
        if (moved) rebuildWidgets();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, Theme.veil(0x78000000));
        Market.frame(g, x, y, w, h, L.t("Dashboard"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        long now = System.currentTimeMillis();
        Market.draw(g, L.t("What comes next"), left, y + HEAD + 7, Market.GOLD);
        Ui.fit(g, L.t("This session: %s").formatted(SessionLogic.time(Session.played())), right, y + HEAD + 7, columnR - 66, Market.GOLD);
        for (int i = 0; i < waits.size() && i < rows(); i++) wait(g, waits.get(i), top + i * ROW, now);
        earned(g, now);
        if (chart()) days(g, chartY());
    }

    /** One bar per day, the last one is today. */
    private void days(GuiGraphics g, int cy) {
        LocalDate today = LocalDate.now();
        double[] values = new double[DayBook.SHOWN];
        double most = 0;
        for (int i = 0; i < values.length; i++) {
            DayBook.Day day = DayBook.of(today.minusDays(values.length - 1 - i));
            values[i] = chartTp ? day.tp : day.money;
            most = Math.max(most, values[i]);
        }
        Market.draw(g, L.t("The last 7 days"), left, cy + 6, Market.GOLD);
        int step = (w - 16) / values.length, bottom = cy + CHART - 13, tall = CHART - 45;
        for (int i = 0; i < values.length; i++) {
            int bx = left + i * step, middle = bx + step / 2, size = most <= 0 ? 0 : (int) Math.round(tall * values[i] / most);
            boolean last = i == values.length - 1;
            g.fill(bx + 5, bottom - 1, bx + step - 5, bottom, Market.LINE);
            if (size > 0) {
                g.fill(bx + 9, bottom - size, bx + step - 9, bottom, last ? Market.GOLD : Market.GOLD_DARK);
                Ui.center(g, (chartTp ? "" : "$") + SessionLogic.amount(values[i]), middle, bottom - size - 10, step - 2, Market.TEXT);
            }
            Ui.center(g, last ? L.t("Today") : DAY.format(today.minusDays(values.length - 1 - i)), middle, bottom + 3, step - 2,
                    last ? Market.GOLD : Market.DIM);
        }
    }

    private void wait(GuiGraphics g, Session.Wait wait, int cy, long now) {
        boolean ready = wait.ready(now);
        Market.box(g, left, cy, columnL, ROW - 2, Market.CARD, ready ? Market.GOLD_DARK : Market.LINE);
        Ui.drawIcon(g, wait.icon(), left + 3, cy + 3);
        int room = columnL - 26 - (wait.key() == null ? 0 : GO + 6);
        Ui.fit(g, wait.name(), left + 23, cy + 3, room, Market.TEXT);
        Ui.fit(g, ready ? L.t("Ready") : SessionLogic.time(wait.at() - now), left + 23, cy + 12, room, ready ? Market.GREEN : Market.DIM);
    }

    private record Card(String icon, String name, String value, String under, double part) {}

    private void earned(GuiGraphics g, long now) {
        List<Card> cards = new ArrayList<>();
        purse(cards, "minecraft:gold_nugget", L.t("Money"), "$", Session.money, now);
        purse(cards, "minecraft:experience_bottle", "TP", "", Session.tp, now);
        List<Map.Entry<String, Session.Mastery>> forms = new ArrayList<>(Session.forms.entrySet());
        for (int i = forms.size() - 1; i >= 0; i--) mastery(cards, forms.get(i), now);
        if (cards.isEmpty()) {
            Market.center(g, L.t("Join the server: your gains appear here."), right + columnR / 2, top + 20, columnR - 8, Market.DIM);
            return;
        }
        for (int i = 0; i < cards.size() && i < rows(); i++) card(g, cards.get(i), top + i * ROW);
    }

    private static void purse(List<Card> cards, String icon, String name, String sign, SessionLogic.Meter meter, long now) {
        if (!meter.known()) return;
        double pace = meter.perHour(now);
        String under = meter.spent > 0 ? L.t("Spent: %s").formatted(sign + SessionLogic.amount(meter.spent)) : "";
        if (pace > 0) under = L.t("%s per hour").formatted(sign + SessionLogic.amount(pace)) + (under.isEmpty() ? "" : "   " + under);
        cards.add(new Card(icon, name, "+" + sign + SessionLogic.amount(meter.gained), under, -1));
    }

    private static void mastery(List<Card> cards, Map.Entry<String, Session.Mastery> entry, long now) {
        SessionLogic.Meter meter = entry.getValue().meter();
        double cap = entry.getValue().cap(), part = cap <= 0 ? 0 : Math.min(1, meter.value() / cap);
        long left = meter.before(cap, now);
        String under = part >= 1 ? L.t("Mastered") : left < 0 ? L.t("%s this session").formatted("+" + SessionLogic.amount(meter.gained))
                : L.t("Full in %s").formatted(SessionLogic.time(left));
        cards.add(new Card("minecraft:nether_star", entry.getKey(), Math.round(part * 1000) / 10.0 + "%", under, part));
    }

    private void card(GuiGraphics g, Card card, int cy) {
        Market.box(g, right, cy, columnR, ROW - 2, Market.CARD, Market.LINE);
        Ui.drawIcon(g, card.icon, right + 3, cy + 3);
        int value = Ui.width(card.value);
        Ui.fit(g, card.name, right + 23, cy + 3, columnR - 32 - value, Market.TEXT);
        Market.draw(g, card.value, right + columnR - 5 - value, cy + 3, Market.GOLD);
        Ui.fit(g, card.under, right + 23, cy + 12, columnR - 28, Market.DIM);
        if (card.part < 0) return;
        g.fill(right + 1, cy + ROW - 4, right + 1 + (int) ((columnR - 2) * card.part), cy + ROW - 3, Market.GOLD);
    }
}
