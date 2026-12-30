package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.FormLogic.Form;
import fr.zenkaismputilities.FormLogic.State;
import fr.zenkaismputilities.Forms.Power;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Le menu des formes. Un clic lance un préset, le crayon ou le clic droit le modifie, à droite le personnage dans sa forme. */
final class FormScreen extends ZScreen {
    private static final int H = 226, CARD_H = 38, GAP = 4, ROWS = 4, SIDE = 104;
    private static final String[] PENCIL = {".......##", "......####", ".....#.###", "....#...#.", "...#...#..", "..#...#...", ".#...#....", ".##.#.....", ".###......"};

    private int left, top, w, cardW, scroll;
    /** Pas de personnage sur une fenêtre trop étroite. */
    private boolean side;
    private String note = "";
    private record Line(String forms, String ki, String key) {}
    private final List<Line> lines = new ArrayList<>();
    private State now;
    private int age;

    private final net.minecraft.client.gui.screens.Screen parent;

    FormScreen(net.minecraft.client.gui.screens.Screen parent) {
        super(L.t("Forms", "Formes"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        side = width >= 474;
        w = side ? 470 : Math.min(360, width - 4);
        cardW = (w - 24 - GAP - (side ? SIDE + 8 : 0)) / 2;
        left = (width - w) / 2;
        top = Math.max(2, (height - H) / 2);
        now = Forms.state();
        clamp();
        // Les noms des formes sont cherchés une fois, pas à chaque image.
        lines.clear();
        for (Power p : Forms.all()) lines.add(new Line(forms(p), ki(p) + (p.skins.isEmpty() ? "" : ", " + p.skins), Forms.keyLabel(p)));
        int y = top + H - 24, each = (w - 24 - 3 * GAP) / 4;
        addRenderableWidget(new Ui.Btn(left + 12, y, each, L.t("New", "Nouveau"), "", () -> {
            Power made = Forms.create();
            if (made == null) note = Forms.all().size() >= PresetLogic.MAX ? L.t("The list is full.", "La liste est pleine.") : L.t("DragonMineZ is not ready yet.", "DragonMineZ n'est pas encore prêt.");
            else open(new FormEditScreen(this, made));
        }).tip(L.t("Makes a preset with your current form and Kaioken. You can then change everything.", "Fait un préset avec ta forme et ton Kaioken du moment. Tu peux ensuite tout changer.")));
        addRenderableWidget(new Ui.Btn(left + 12 + each + GAP, y, each, L.t("Base form", "Forme de base"), "", () -> {
            minecraft.setScreen(null);
            Forms.base();
        }).tip(L.t("Leaves the form and the Kaioken. Your Ki does not change.", "Quitte la forme et le Kaioken. Le Ki ne change pas.")));
        addRenderableWidget(KeyBind.button(left + 12 + 2 * (each + GAP), y, each, L.t("Next", "Suivant"), ClientEvents.NEXT_FORM, this::rebuildWidgets)
                .tip(L.t("One key to go from one preset to the next, in the order of the list. Delete removes it.", "Une seule touche pour passer d'un préset au suivant, dans l'ordre de la liste. Suppr l'enlève.")));
        addRenderableWidget(new Ui.Btn(left + 12 + 3 * (each + GAP), y, each, L.t("Done", "Terminé"), "", this::onClose));
    }

    static String forms(Power p) {
        String form = p.form == null ? "" : Forms.label(Form.of(p.form), false);
        String stack = p.stack == null || p.stack.isEmpty() ? "" : Forms.label(Form.of(p.stack), true);
        if (form.isEmpty() && stack.isEmpty()) return L.t("Form unchanged", "Forme inchangée");
        return form.isEmpty() ? stack : stack.isEmpty() ? form : form + " + " + stack;
    }

    static String ki(Power p) {
        return p.ki == FormLogic.MAX ? L.t("Ki at maximum", "Ki au maximum") : p.ki == FormLogic.KEEP ? L.t("Ki unchanged", "Ki inchangé") : L.t("Ki at %s%%", "Ki à %s %%").formatted(p.ki);
    }

    private void clamp() {
        scroll = Math.max(0, Math.min(scroll, (Forms.all().size() + 1) / 2 - ROWS));
    }

    private int cardX(int i) {
        return left + 12 + i % 2 * (cardW + GAP);
    }

    private int cardY(int i) {
        return top + 30 + (i / 2 - scroll) * (CARD_H + GAP);
    }

    private int at(double mx, double my) {
        for (int i = scroll * 2; i < Math.min(Forms.all().size(), (scroll + ROWS) * 2); i++) {
            if (mx >= cardX(i) && mx < cardX(i) + cardW && my >= cardY(i) && my < cardY(i) + CARD_H) return i;
        }
        return -1;
    }

    private boolean pencil(int i, double mx) {
        return mx >= cardX(i) + cardW - 20;
    }

    @Override
    public void tick() {
        // Le préset en cours est relu quatre fois par seconde.
        if (++age % 5 == 0) now = Forms.state();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (KeyBind.key(keyCode, scanCode)) {
            rebuildWidgets();
            return true;
        }
        // Les touches des présets marchent aussi ici.
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        for (Power p : List.copyOf(Forms.all())) {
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
        Power p = Forms.all().get(i);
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
        Ui.banner(g, width / 2, top + 7, w - 40, L.t("Forms", "Formes"));
        List<Power> all = Forms.all();
        int over = at(mouseX, mouseY);
        for (int i = scroll * 2; i < Math.min(Math.min(all.size(), lines.size()), (scroll + ROWS) * 2); i++) {
            Power p = all.get(i);
            Line line = lines.get(i);
            int x = cardX(i), y = cardY(i), room = cardW - 48, middle = x + 25 + room / 2;
            boolean edit = i == over && pencil(i, mouseX), on = Forms.active(p, now);
            // Le préset en cours est entouré.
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
        Forms.preview(g, x + SIDE / 2, y + track - 30, 52, mouseX, mouseY, shown == null ? null : Form.of(shown.form), shown == null ? null : Form.of(shown.stack));
        g.disableScissor();
        String text = !note.isEmpty() ? note : shown != null ? shown.name : all.isEmpty() ? L.t("No preset.", "Aucun préset.") : L.t("Right now", "En ce moment");
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        Ui.center(g, text, x + SIDE / 2, y + track - 22, SIDE - 8, Ui.TEXT);
        Ui.center(g, L.t("Click: launch. Pencil: edit.", "Clic : lancer. Crayon : modifier."), x + SIDE / 2, y + track - 11, SIDE - 8, Ui.SECTION);
        g.pose().popPose();
    }
}
