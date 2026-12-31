package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** La barre d'émotes du chat : son ordre, ses émotes et sa transparence. En bas, toutes celles du serveur. */
public final class EmoteScreen extends ZScreen {
    private static final int CELL = 15, STRIP = 44, GRID = 94;

    private final Screen parent;
    private List<Emotes.Emote> bar = List.of(), found = List.of();
    private String search = "";
    /** Émote tenue par la souris dans la barre, ou -1. */
    private int held = -1;
    private int left, top, w, h, stripX, gridX, columns, rows, scroll, shift, seen;

    public EmoteScreen(Screen parent) {
        super(L.t("Emote bar", "Barre d'émotes"));
        this.parent = parent;
    }

    /** Valeur du bouton qui ouvre cet écran. */
    static String state() {
        List<String> pick = Settings.get().emotePick;
        return pick == null ? "Auto" : pick.size() + " / " + Settings.MAX_EMOTES;
    }

    @Override
    protected void init() {
        w = Math.min(334, width - 4);
        h = Math.min(250, height - 4);
        left = (width - w) / 2;
        top = (height - h) / 2;
        columns = (w - 26) / CELL;
        gridX = left + (w - 6 - columns * CELL) / 2;
        rows = Math.max(1, (h - GRID - 32) / CELL);
        bar = Emotes.bar();
        filter();
        seen = Math.min(bar.size(), (w - 20) / CELL);
        shift = Math.max(0, Math.min(shift, bar.size() - seen));

        Settings s = Settings.get();
        EditBox box = Ui.input(left + 11, top + 72, w / 2 - 14, 14, L.t("Search", "Recherche"), 30);
        box.setHint(Ui.text(L.t("Search", "Recherche")));
        box.setValue(search);
        box.setResponder(v -> {
            search = v;
            scroll = 0;
            filter();
        });
        addRenderableWidget(box);
        addRenderableWidget(new Ui.Toggle(left + w / 2 + 2, top + 71, w / 2 - 12, L.t("Automatic", "Automatique"), s.emotePick == null, () -> {
            if (s.emotePick == null) edit();
            else s.emotePick = null;
            rebuildWidgets();
        }).tip(L.t("ON: the most used in the chat come first. OFF: your choice and your order, nothing moves by itself.",
                "OUI : les plus utilisées dans le chat sont devant. NON : ton choix et ton ordre, rien ne bouge tout seul.")));
        addRenderableWidget(new Ui.Slider(left + 11, top + h - 25, w / 2 - 14, L.t("Opacity", "Opacité"), s.emoteOpacity, Settings.MIN_EMOTE_OPACITY, 1,
                v -> s.emoteOpacity = v, Ui::percent).tip(L.t("Of the bar in the chat. It is fully visible under the mouse.",
                "Celle de la barre dans le chat. Sous la souris, elle est toujours bien visible.")));
        addRenderableWidget(new Ui.Btn(left + w / 2 + 2, top + h - 25, w / 2 - 12, L.t("Back", "Retour"), "", this::onClose));
    }

    private void filter() {
        String wanted = search.trim().toLowerCase(Locale.ROOT).replace(":", "").replace(' ', '_');
        found = new ArrayList<>();
        for (Emotes.Known known : Emotes.all()) if (known.words().contains(wanted)) found.add(known.emote());
        scroll = Math.max(0, Math.min(scroll, lines() - rows));
    }

    private int lines() {
        return (found.size() + columns - 1) / columns;
    }

    /** Le choix du joueur, qui part de ce qu'il voit déjà. */
    private List<String> edit() {
        Settings s = Settings.get();
        if (s.emotePick == null) {
            s.emotePick = new ArrayList<>();
            for (Emotes.Emote emote : bar) s.emotePick.add(emote.name());
        }
        return s.emotePick;
    }

    private void changed() {
        bar = Emotes.bar();
        rebuildWidgets();
    }

    private int inStrip(double mx, double my) {
        int index = (int) Math.floor((mx - stripX) / CELL);
        return my >= top + STRIP && my < top + STRIP + CELL && index >= 0 && index < seen ? index + shift : -1;
    }

    private int inGrid(double mx, double my) {
        int x = (int) Math.floor((mx - gridX) / CELL), y = (int) Math.floor((my - top - GRID) / CELL), index = (y + scroll) * columns + x;
        return x >= 0 && x < columns && y >= 0 && y < rows && index < found.size() ? index : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int at = inStrip(mx, my);
        if (at >= 0) {
            Sfx.click();
            if (button == 1) {
                edit().remove(bar.get(at).name());
                changed();
            } else if (button == 0) held = at;
            return true;
        }
        int picked = button == 0 ? inGrid(mx, my) : -1;
        if (picked < 0) return super.mouseClicked(mx, my, button);
        String name = found.get(picked).name();
        List<String> pick = edit();
        // Un clic l'ajoute à la fin, un autre la retire.
        if (pick.remove(name) || pick.size() < Settings.MAX_EMOTES) {
            if (!bar.contains(found.get(picked))) pick.add(name);
            Sfx.click();
        }
        changed();
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (held < 0) return super.mouseDragged(mx, my, button, dx, dy);
        int to = shift + Math.max(0, Math.min(seen - 1, (int) Math.floor((mx - stripX) / CELL)));
        if (to == held) return true;
        List<String> pick = edit();
        // Par nom : une émote que le serveur n'a plus occupe encore une place dans la liste.
        String name = bar.get(held).name(), target = bar.get(to).name();
        int place = pick.indexOf(target);
        pick.remove(name);
        pick.add(place, name);
        bar = Emotes.bar();
        held = to;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (held >= 0 && button == 0) {
            held = -1;
            rebuildWidgets();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (inStrip(mx, my) >= 0) {
            shift = Math.max(0, Math.min(shift - (int) Math.signum(scrollY) * 3, bar.size() - seen));
            return true;
        }
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), lines() - rows));
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, w, h);
        Ui.banner(g, width / 2, top + 7, 200, L.t("Emote bar", "Barre d'émotes"));
        Ui.center(g, bar.size() >= Settings.MAX_EMOTES ? L.t("Full: right click one to remove it", "Pleine : clic droit sur une émote pour la retirer") : L.t("Drag to move, right click to remove. Click one below to add it.",
                "Glisse pour déplacer, clic droit pour retirer. Clique en dessous pour en ajouter."), width / 2, top + 29, w - 20, Ui.LABEL);
        stripX = width / 2 - seen * CELL / 2;
        int y = top + STRIP, over = held >= 0 ? held : inStrip(mouseX, mouseY);
        if (bar.isEmpty()) Ui.center(g, L.t("Empty: click an emote below", "Vide : clique une émote en dessous"), width / 2, y + 4, w - 20, Ui.VALUE);
        else {
            // Aussi transparente que dans le chat, pour voir le réglage.
            HudAlpha.begin(g, Settings.get().emoteOpacity);
            g.fill(stripX - 1, y - 1, stripX + seen * CELL + 1, y + CELL + 1, Ui.ORANGE);
            g.fill(stripX, y, stripX + seen * CELL, y + CELL, 0xFF000000 | Ui.INNER);
            for (int i = shift; i < shift + seen; i++) {
                int x = stripX + (i - shift) * CELL;
                if (i == over) g.fill(x, y, x + CELL, y + CELL, i == held ? Ui.ORANGE : Ui.ORANGE_DARK);
                Ui.emote(g, bar.get(i).glyph(), x + 3, y + 4);
            }
            HudAlpha.end(g);
        }
        over = held >= 0 ? -1 : inGrid(mouseX, mouseY);
        for (int i = scroll * columns; i < Math.min(found.size(), (scroll + rows) * columns); i++) {
            int x = gridX + i % columns * CELL, line = top + GRID + (i / columns - scroll) * CELL;
            if (bar.contains(found.get(i))) g.fill(x, line, x + CELL - 1, line + CELL - 1, Ui.ORANGE_DARK);
            if (i == over) g.renderOutline(x, line, CELL - 1, CELL - 1, Ui.ORANGE);
            Ui.emote(g, found.get(i).glyph(), x + 3, line + 3);
        }
        if (found.isEmpty()) Ui.center(g, L.t("No emote found", "Aucune émote trouvée"), width / 2, top + GRID + 20, w - 20, Ui.LABEL);
        Ui.scrollbar(g, left + w - 9, top + GRID, rows * CELL, scroll * CELL, (lines() - rows) * CELL);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (held >= 0) return;
        int strip = inStrip(mouseX, mouseY), grid = inGrid(mouseX, mouseY);
        if (strip < 0 && grid < 0) return;
        g.renderTooltip(Ui.font(), Ui.text(":" + (strip >= 0 ? bar.get(strip) : found.get(grid)).name() + ":"), mouseX, mouseY);
    }
}
