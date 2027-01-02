package fr.zenkaismputilities.form;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.KeyBind;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.form.FormBook.Power;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.form.FormLogic.State;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** The forms menu. A click starts a preset, the pencil or right click edits it, the character in its form is on the right. */
public final class FormScreen extends ZScreen {
    private static final int H = 226, CARD_H = 38, GAP = 4, ROWS = 4, SIDE = 104;
    private static final String[] PENCIL = {".......##", "......####", ".....#.###", "....#...#.", "...#...#..", "..#...#...",
            ".#...#....", ".##.#.....", ".###......"};

    private int left, top, w, cardW, scroll;
    /** No character on a window that is too narrow. */
    private boolean side;
    private String note = "";
    private record Line(String forms, String ki, String key) {}
    private final List<Line> lines = new ArrayList<>();
    private State now;
    private int age;

    private final Screen parent;

    public FormScreen(Screen parent) {
        super(L.t("Forms"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        side = width >= 474;
        w = side ? 470 : Math.min(360, width - 4);
        cardW = (w - 24 - GAP - (side ? SIDE + 8 : 0)) / 2;
        left = (width - w) / 2;
        top = Math.max(2, (height - H) / 2);
        now = FormApi.state();
        clamp();
        // Form names are looked up once, not on every frame.
        lines.clear();
        for (Power p : FormBook.all()) lines.add(new Line(forms(p), ki(p) + (p.skins.isEmpty() ? "" : ", " + p.skins),
                FormBook.keyLabel(p)));
        int y = top + H - 24, each = (w - 24 - 3 * GAP) / 4;
        addRenderableWidget(new Ui.Btn(left + 12, y, each, L.t("New"), "", () -> {
            Power made = FormBook.create();
            if (made == null) note = FormBook.all().size() >= PresetLogic.MAX ? L.t("The list is full.") : L.t("DragonMineZ is not ready yet.");
            else open(new FormEditScreen(this, made));
        }).tip(L.t("Makes a preset with your current form and Kaioken. You can then change everything.")));
        addRenderableWidget(new Ui.Btn(left + 12 + each + GAP, y, each, L.t("Base form"), "", () -> {
            minecraft.setScreen(null);
            Forms.base();
        }).tip(L.t("Leaves the form and the Kaioken. Your Ki does not change.")));
        addRenderableWidget(KeyBind.button(left + 12 + 2 * (each + GAP), y, each, L.t("Next"), ModKeys.NEXT_FORM, this::rebuildWidgets)
                .tip(L.t("One key to go from one preset to the next, in the order of the list. Delete removes it.")));
        addRenderableWidget(new Ui.Btn(left + 12 + 3 * (each + GAP), y, each, L.t("Done"), "", this::onClose));
    }

    static String forms(Power p) {
        String form = p.form == null ? "" : FormApi.label(Form.of(p.form), false);
        String stack = p.stack == null || p.stack.isEmpty() ? "" : FormApi.label(Form.of(p.stack), true);
        if (form.isEmpty() && stack.isEmpty()) return L.t("Form unchanged");
        return form.isEmpty() ? stack : stack.isEmpty() ? form : form + " + " + stack;
    }

    static String ki(Power p) {
        return p.ki == FormLogic.MAX ? L.t("Ki at maximum") : p.ki == FormLogic.KEEP ? L.t("Ki unchanged")
                : L.t("Ki at %s%%").formatted(Math.max(0, p.ki));
    }

    private void clamp() {
        scroll = Math.max(0, Math.min(scroll, (FormBook.all().size() + 1) / 2 - ROWS));
    }

    private int cardX(int i) {
        return left + 12 + i % 2 * (cardW + GAP);
    }

    private int cardY(int i) {
        return top + 30 + (i / 2 - scroll) * (CARD_H + GAP);
    }

    private int at(double mx, double my) {
        for (int i = scroll * 2; i < Math.min(FormBook.all().size(), (scroll + ROWS) * 2); i++) {
            if (mx >= cardX(i) && mx < cardX(i) + cardW && my >= cardY(i) && my < cardY(i) + CARD_H) return i;
        }
        return -1;
    }

    private boolean pencil(int i, double mx) {
        return mx >= cardX(i) + cardW - 20;
    }

    @Override
    public void tick() {
        // The current preset is read again four times per second.
        if (++age % 5 == 0) now = FormApi.state();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (KeyBind.key(keyCode, scanCode)) {
            rebuildWidgets();
            return true;
        }
        // Preset keys work here too.
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        for (Power p : List.copyOf(FormBook.all())) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || !p.key.equals(key.getName())) continue;
            minecraft.setScreen(null);
            Forms.launch(p);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        KeyBind.cancel();
        super.removed();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (KeyBind.mouse(button)) {
            rebuildWidgets();
            return true;
        }
        if (super.mouseClicked(mx, my, button)) return true;
        int i = button == 0 || button == 1 ? at(mx, my) : -1;
        if (i < 0) return false;
        Sfx.click();
        Power p = FormBook.all().get(i);
        if (button == 1 || pencil(i, mx)) open(new FormEditScreen(this, p));
        else {
            minecraft.setScreen(null);
            Forms.launch(p);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        clamp();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, w, H);
        Ui.banner(g, width / 2, top + 7, w - 40, L.t("Forms"));
        List<Power> all = FormBook.all();
        int over = at(mouseX, mouseY);
        for (int i = scroll * 2; i < Math.min(Math.min(all.size(), lines.size()), (scroll + ROWS) * 2); i++) {
            Power p = all.get(i);
            Line line = lines.get(i);
            int x = cardX(i), y = cardY(i), room = cardW - 48, middle = x + 25 + room / 2;
            boolean edit = i == over && pencil(i, mouseX), on = FormBook.active(p, now);
            // The current preset is outlined.
            if (on) g.fill(x - 1, y - 1, x + cardW + 1, y + CARD_H + 1, Ui.ORANGE_LIGHT);
            g.fill(x, y, x + cardW, y + CARD_H, on ? 0xFF14110C : 0x90000000);
            if (i == over && !edit) g.fill(x, y, x + cardW, y + CARD_H, Ui.ORANGE_DARK);
            g.fill(x, y, x + 2, y + CARD_H, Ui.ORANGE);
            Ui.drawIcon(g, p.icon, x + 6, y + (line.key.isEmpty() ? 11 : 5));
            if (!line.key.isEmpty()) Ui.center(g, line.key, x + 14, y + 26, 22, Ui.SECTION);
            Ui.center(g, p.name, middle, y + 4, room, Ui.TEXT);
            Ui.center(g, line.forms, middle, y + 16, room, Ui.VALUE);
            Ui.center(g, line.ki, middle, y + 27, room, Ui.LABEL);
            if (edit) g.fill(x + cardW - 20, y, x + cardW, y + CARD_H, 0x60FFFFFF);
            Ui.sprite(g, PENCIL, x + cardW - 15, y + 14, edit ? Ui.TEXT : Ui.MUTED);
        }
        int track = ROWS * (CARD_H + GAP) - GAP;
        Ui.scrollbar(g, left + 12 + 2 * cardW + GAP + 2, top + 30, track, scroll, Math.max(0, (all.size() + 1) / 2 - ROWS));
        if (!side) return;
        int x = left + w - 12 - SIDE, y = top + 30;
        g.fill(x, y, x + SIDE, y + track, 0x90000000);
        Power shown = over >= 0 && over < all.size() ? all.get(over) : null;
        g.enableScissor(x, y, x + SIDE, y + track);
        FormApi.preview(g, x + SIDE / 2, y + track - 30, 52, mouseX, mouseY, shown == null ? null : Form.of(shown.form),
                shown == null ? null : Form.of(shown.stack));
        g.disableScissor();
        String text = !note.isEmpty() ? note : shown != null ? shown.name : all.isEmpty() ? L.t("No preset.") : L.t("Right now");
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        Ui.center(g, text, x + SIDE / 2, y + track - 22, SIDE - 8, Ui.TEXT);
        Ui.center(g, L.t("Click: launch. Pencil: edit."), x + SIDE / 2, y + track - 11, SIDE - 8, Ui.SECTION);
        g.pose().popPose();
    }
}
