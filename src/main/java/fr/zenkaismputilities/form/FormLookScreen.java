package fr.zenkaismputilities.form;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.form.FormApi.Choice;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Choice of the body shown over the form: the list on the left, the character on the right. */
public final class FormLookScreen extends ZScreen {
    private static final int W = 330, H = 226, LIST = 176, ROW = 13, SHOWN = 11;

    /** id: null to leave it alone, "" for the real form. A title has no choice behind it. */
    private record Line(String id, String label, boolean ready, boolean title) {}

    private final Screen parent;
    private final Consumer<String> picked;
    private final List<Line> lines = new ArrayList<>();
    private String chosen;
    private int left, top, scroll;

    /** The choice that applies to every form. */
    public FormLookScreen(Screen parent) {
        this(parent, false, FormLook.mine(), FormLook::choose);
    }

    FormLookScreen(Screen parent, boolean unchanged, String chosen, Consumer<String> picked) {
        super(L.t("Form appearance"));
        this.parent = parent;
        this.chosen = chosen;
        this.picked = picked;
        if (unchanged) lines.add(new Line(null, FormLook.label(null), true, false));
        lines.add(new Line("", FormLook.label(""), true, false));
        lines.add(new Line(FormLogic.BASE, FormLook.label(FormLogic.BASE), true, false));
        String group = "";
        for (Choice choice : FormApi.choices(false)) {
            if (!FormLogic.replaceable(choice.form().name())) continue;
            if (!choice.group().equals(group)) lines.add(new Line("", group = choice.group(), false, true));
            lines.add(new Line(choice.form().id(), choice.label(), choice.ready(), false));
        }
        for (Choice choice : FormApi.choices(true)) {
            if (!choice.form().same(FormLogic.ULTIMATE)) continue;
            lines.add(new Line("", choice.group(), false, true));
            lines.add(new Line(FormLogic.ULTIMATE.id(), choice.label(), choice.ready(), false));
        }
        for (int i = 0; i < lines.size(); i++) if (on(lines.get(i))) scroll = i - SHOWN / 2;
    }

    private boolean on(Line line) {
        return !line.title && Objects.equals(line.id, chosen);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        clamp();
        addRenderableWidget(new Ui.Btn(left + W - 92, top + H - 24, 80, L.t("Done"), "", this::onClose));
    }

    private void clamp() {
        scroll = Math.max(0, Math.min(scroll, lines.size() - SHOWN));
    }

    private int listY() {
        return top + 46;
    }

    private int rowAt(double mx, double my) {
        int i = (int) Math.floor((my - listY()) / ROW);
        return mx >= left + 12 && mx < left + 12 + LIST - 4 && i >= 0 && i < SHOWN && i + scroll < lines.size() ? i + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int row = button == 0 ? rowAt(mx, my) : -1;
        if (row < 0 || lines.get(row).title || !lines.get(row).ready) return false;
        chosen = lines.get(row).id;
        picked.accept(chosen);
        Sfx.click();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        clamp();
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("Form appearance"));
        Ui.center(g, L.t("Your body changes, not your aura, your size nor your strength."), width / 2, top + 32, W - 24, Ui.LABEL);
        int over = rowAt(mouseX, mouseY), x = left + 12;
        Line pointed = over < 0 || lines.get(over).title ? null : lines.get(over);
        for (int i = scroll; i < Math.min(lines.size(), scroll + SHOWN); i++) {
            Line line = lines.get(i);
            int y = listY() + (i - scroll) * ROW;
            if (line.title) {
                Ui.center(g, line.label, x + (LIST - 4) / 2, y + 3, LIST - 30, Ui.SECTION);
                continue;
            }
            g.fill(x, y, x + LIST - 4, y + ROW - 1, on(line) ? Ui.ORANGE_DARK : i == over && line.ready ? 0x40FFFFFF : 0x60000000);
            Ui.center(g, line.label, x + (LIST - 4) / 2, y + 2, LIST - 14, on(line) ? Ui.TEXT : line.ready ? Ui.LABEL : Ui.MUTED);
        }
        Ui.scrollbar(g, x + LIST - 2, listY(), SHOWN * ROW, scroll * ROW, Math.max(0, (lines.size() - SHOWN) * ROW));
        Ui.center(g, pointed != null && !pointed.ready ? L.t("Not unlocked yet.") : L.t("The other players of the mod see it too."),
                x + LIST / 2, top + H - 20, LIST, Ui.SECTION);
        int from = x + LIST + 8, end = left + W - 12, floor = listY() + SHOWN * ROW;
        g.fill(from, listY(), end, floor, 0x90000000);
        String shown = pointed == null ? chosen : pointed.id;
        g.enableScissor(from, listY(), end, floor);
        FormLook.preview(g, (from + end) / 2, floor - 14, 44, mouseX, mouseY, shown == null ? "" : shown);
        g.disableScissor();
    }
}
