package fr.zenkaismputilities.remind;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.item.Senzuwarma;
import fr.zenkaismputilities.ui.IconPicker;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** The reminders: the list and the time left on the left, the chosen one on the right. Everything applies at once. */
public final class ReminderScreen extends ZScreen {
    private static final int W = 400, H = 226, ROW = 22, LIST = 184, SHOWN = 7;
    private static final int[] DELAYS = {5, 15, 30, 60, 120};

    private final Screen parent;
    private int chosen, left, top, scroll;
    private boolean sure;

    public ReminderScreen(Screen parent) {
        super(L.t("My reminders"));
        this.parent = parent;
    }

    private void select(int index) {
        chosen = Math.max(0, index);
        sure = false;
        rebuildWidgets();
    }

    private static void restart(Reminder r) {
        ReminderLogic.start(r, System.currentTimeMillis());
    }

    @Override
    protected void init() {
        List<Reminder> all = Reminders.all();
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        int foot = top + H - 24, x = left + LIST + 24, w = left + W - 12 - x;
        chosen = Math.max(0, Math.min(chosen, all.size() - 1));
        scroll = Math.max(0, Math.min(scroll, all.size() - SHOWN));
        if (all.size() < ReminderLogic.MAX) addRenderableWidget(new Ui.Btn(left + 12, foot, LIST, L.t("New reminder"), "", () -> {
            Reminders.add(new Reminder(L.t("Drink some water"), 30, false));
            scroll = all.size();
            select(all.size() - 1);
        }));
        addRenderableWidget(new Ui.Btn(left + W - 72, foot, 60, L.t("Done"), "", this::onClose));
        if (!all.isEmpty()) editor(all.get(chosen), x, w);
    }

    private void editor(Reminder r, int x, int w) {
        EditBox text = Ui.input(x + 1, top + 43, w - 2, 14, L.t("My text"), ReminderLogic.MAX_TEXT);
        text.setValue(r.text);
        text.setResponder(typed -> {
            String clean = ReminderLogic.clean(typed);
            if (!clean.isEmpty()) r.text = clean;
        });
        addRenderableWidget(text);
        setInitialFocus(text);
        int part = w / DELAYS.length;
        for (int i = 0; i < DELAYS.length; i++) {
            int minutes = DELAYS[i];
            addRenderableWidget(new Ui.Btn(x + i * part, top + 74, part - 2, ReminderLogic.time(minutes), "", () -> delay(r, minutes)).lit(r.minutes == minutes));
        }
        addRenderableWidget(new Ui.Btn(x, top + 93, 24, "-", "", () -> delay(r, r.minutes - (hasShiftDown() ? 10 : 1))));
        addRenderableWidget(new Ui.Btn(x + w - 26, top + 93, 24, "+", "", () -> delay(r, r.minutes + (hasShiftDown() ? 10 : 1))));
        addRenderableWidget(new Ui.Toggle(x, top + 114, w, L.t("Again and again"), r.repeat, () -> {
            r.repeat = !r.repeat;
            rebuildWidgets();
        }).tip(L.t("ON: it comes back after each delay, as long as you play. OFF: only once.")));
        addRenderableWidget(new Ui.Toggle(x, top + 133, w, L.t("Counting"), r.next > 0, () -> {
            if (r.next > 0) r.next = 0;
            else restart(r);
            rebuildWidgets();
        }).tip(L.t("Turned on again, it starts from the whole delay.")));
        int half = (w - 4) / 2;
        addRenderableWidget(new Ui.Btn(x, top + 154, half, L.t("Icon"), "", () -> open(new IconPicker(this, r.icon, icon -> r.icon = icon))));
        addRenderableWidget(new Ui.Btn(x + half + 4, top + 154, half, "Senzuwarma", "", () -> {
            r.icon = "";
            rebuildWidgets();
        }).lit(r.icon.isEmpty()));
        addRenderableWidget(new Ui.Btn(x, top + 173, half, L.t("See it"), "", () -> {
            Reminders.show(r);
            minecraft.setScreen(null);
        }).tip(L.t("Closes this page and shows the banner now.")));
        addRenderableWidget(new Ui.Btn(x + half + 4, top + 173, half, sure ? L.t("Sure? Click again") : L.t("Delete"), "", () -> {
            if (sure) {
                Reminders.all().remove(r);
                select(chosen - 1);
            } else {
                sure = true;
                rebuildWidgets();
            }
        }));
    }

    private void delay(Reminder r, int minutes) {
        r.minutes = Math.max(1, Math.min(ReminderLogic.MAX_MINUTES, minutes));
        restart(r);
        rebuildWidgets();
    }

    private int rowAt(double mx, double my) {
        int i = (int) Math.floor((my - top - 34) / ROW);
        return mx >= left + 12 && mx < left + 12 + LIST && i >= 0 && i < SHOWN && i + scroll < Reminders.all().size() ? i + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        int row = button == 0 ? rowAt(mx, my) : -1;
        if (row < 0) return false;
        Sfx.click();
        select(row);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(dy), Reminders.all().size() - SHOWN));
        return true;
    }

    @Override
    public void removed() {
        Settings.get().save();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("My reminders"));
        List<Reminder> all = Reminders.all();
        int x = left + LIST + 24, w = left + W - 12 - x;
        if (all.isEmpty()) {
            Ui.center(g, L.t("Your text, when you want it, in the Senzuwarma banner."), width / 2, top + H / 2 - 12, W - 40, Ui.TEXT);
            Ui.center(g, L.t("Faster, in the chat: %s").formatted("/zmpuremind 20 senzu"), width / 2, top + H / 2 + 4, W - 40, Ui.MUTED);
            return;
        }
        long now = System.currentTimeMillis();
        int over = rowAt(mouseX, mouseY);
        for (int i = scroll; i < Math.min(all.size(), scroll + SHOWN); i++) {
            Reminder r = all.get(i);
            int rx = left + 12, y = top + 34 + (i - scroll) * ROW;
            g.fill(rx, y, rx + LIST, y + ROW - 2, i == chosen ? Ui.ORANGE_DARK : i == over ? 0x40FFFFFF : 0x60000000);
            if (r.icon.isEmpty()) Senzuwarma.draw(g, Senzuwarma.meal(), rx + 2, y + 2, 16);
            else Ui.drawIcon(g, r.icon, rx + 2, y + 2);
            Ui.center(g, r.text.length() > 22 ? r.text.substring(0, 21).strip() + "..." : r.text, rx + 69, y + 6, 92, r.next > 0 ? Ui.TEXT : Ui.MUTED);
            Ui.center(g, r.next > 0 ? L.t("in %s").formatted(ReminderLogic.time(ReminderLogic.left(r, now))) : L.t("Paused"),
                    rx + LIST - 32, y + 6, 58, r.next > 0 ? Ui.VALUE : Ui.MUTED);
        }
        Ui.scrollbar(g, left + 12 + LIST + 2, top + 34, SHOWN * ROW, scroll * ROW, (all.size() - SHOWN) * ROW);
        Ui.draw(g, L.t("My text"), x, top + 32, Ui.LABEL);
        Ui.draw(g, L.t("Delay"), x, top + 63, Ui.LABEL);
        Ui.center(g, ReminderLogic.time(all.get(chosen).minutes), x + w / 2 - 1, top + 97, w - 60, Ui.VALUE);
    }
}
