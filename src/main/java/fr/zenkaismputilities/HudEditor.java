package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.client.gui.overlay.GuiOverlayManager;
import net.minecraftforge.client.gui.overlay.NamedGuiOverlay;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Glisser pour déplacer, molette pour la taille, Suppr pour masquer, zones à effacer. Le panneau se déplace par
 * son titre et s'agrandit par son coin : ses boutons sont placés dans son propre repère, agrandi au dessin.
 */
public final class HudEditor extends ZScreen {
    private static final int PANEL = 240, TITLE = 26, LIST_ROWS = 9, LIST_LINE = 12;
    /** Largeur d'un élément qui reste toujours à l'écran : on peut le rattraper. */
    private static final int GRIP = 12;

    private enum Drag { NONE, ELEMENT, PANEL, CORNER, ZONE }

    private final List<String> ids = new ArrayList<>();
    private static String selected = HudLayout.HOTBAR;
    private static boolean folded;
    private boolean erasing, listing;
    private int scroll;
    private List<String> listed = List.of();
    private Drag drag = Drag.NONE;
    private double startX, startY, endX, endY;
    /** Au début du geste : décalage et zone de l'élément, ou place et taille du panneau. */
    private double fromX, fromY, fromScale;
    private double[] fromRect;
    private List<FormattedCharSequence> note = List.of();
    private String noted = "";

    public HudEditor() {
        super(L.t("Interface editor", "Éditeur d'interface"));
        for (NamedGuiOverlay overlay : GuiOverlayManager.getOverlays()) {
            String id = overlay.id().toString();
            if (!HudPreview.IGNORED.contains(id)) ids.add(id);
        }
        ZenkaiSMPUtilities.LOGGER.info("HUD elements: {}", ids);
    }

    // ---- panneau ----

    private double scale() {
        return Settings.get().editorScale;
    }

    private int panelHeight() {
        if (folded) return TITLE + 2;
        return listing ? 48 + LIST_ROWS * LIST_LINE + 8 : 138 + note.size() * 10 + 4;
    }

    private double panelX() {
        return Math.max(0, width - PANEL * scale()) * Settings.get().editorX;
    }

    private double panelY() {
        return Math.max(0, height - panelHeight() * scale()) * Settings.get().editorY;
    }

    private double localX(double x) {
        return (x - panelX()) / scale();
    }

    private double localY(double y) {
        return (y - panelY()) / scale();
    }

    private boolean overPanel(double x, double y) {
        double lx = localX(x), ly = localY(y);
        return lx >= 0 && lx < PANEL && ly >= 0 && ly < panelHeight();
    }

    private boolean overCorner(double x, double y) {
        return overPanel(x, y) && localX(x) >= PANEL - 12 && localY(y) >= panelHeight() - 12;
    }

    @Override
    protected void init() {
        HudPreview.on = true;
        if (!ids.contains(selected)) selected = ids.get(0);
        addRenderableWidget(new Ui.Btn(PANEL - 21, 5, 16, folded ? "+" : "-", "", () -> {
            folded = !folded;
            listing = false;
            rebuildWidgets();
        }).tip(folded ? L.t("Open the panel again.", "Rouvrir le panneau.")
                : L.t("Fold the panel to see behind it.", "Replier le panneau pour voir derrière.")));
        if (folded) return;
        int x = 8;
        addRenderableWidget(new Ui.Btn(x, 28, 20, "<", "", () -> step(-1)).tip(L.t("Previous element.", "Élément précédent.")));
        addRenderableWidget(new Ui.Btn(x + 204, 28, 20, ">", "", () -> step(1)).tip(L.t("Next element.", "Élément suivant.")));
        if (listing) {
            addRenderableWidget(new Ui.Btn(x + 24, 28, 176, L.t("Back", "Retour"), "", () -> list(false)));
            return;
        }
        Settings s = Settings.get();
        String id = selected;
        Settings.Element e = s.layout.get(id);
        addRenderableWidget(new Ui.Btn(x + 24, 28, 176, L.t("All elements", "Tous les éléments"), "" + ids.size(), () -> list(true))
                .tip(L.t("Choose an element by its name. The ones on screen come first.",
                        "Choisir un élément par son nom. Ceux qui sont à l'écran sont en premier.")));
        addRenderableWidget(new Ui.Slider(x, 46, 110, L.t("Size", "Taille"), e == null ? 1.0 : e.scale, 0.4, 2.5,
                v -> s.element(selected).scale = v, Ui::percent).tip(L.t("Size of the selected element.", "Taille de l'élément sélectionné.")));
        addRenderableWidget(new Ui.Btn(x + 114, 46, 110,
                s.isHidden(id) ? L.t("Show", "Afficher") : L.t("Hide", "Masquer"), "", this::hide)
                .tip(L.t("Show or hide the selected element (Delete key).", "Afficher ou masquer l'élément (touche Suppr).")));
        String[] anchors = {L.t("top left", "haut gauche"), L.t("top", "haut"), L.t("top right", "haut droite"),
                L.t("left", "gauche"), L.t("center", "centre"), L.t("right", "droite"),
                L.t("bottom left", "bas gauche"), L.t("bottom", "bas"), L.t("bottom right", "bas droite")};
        String anchor = e == null || e.anchor < 0 ? "auto" : anchors[e.anchor];
        addRenderableWidget(new Ui.Btn(x, 64, 110, L.t("Anchor", "Ancre"), anchor, () -> {
            Settings.Element el = s.element(selected);
            el.anchor = el.anchor >= 8 ? -1 : el.anchor + 1;
            rebuildWidgets();
        }).tip(L.t("Screen point the element stays attached to when the window changes size.", "Point de l'écran auquel l'élément reste accroché quand la fenêtre change de taille.")));
        addRenderableWidget(new Ui.Btn(x + 114, 64, 110, L.t("Reset this", "Remettre"), "", () -> {
            s.layout.remove(selected);
            rebuildWidgets();
        }).tip(L.t("Put this element back in its original place and size.", "Remettre cet élément à sa place et sa taille d'origine.")));
        addRenderableWidget(new Ui.Btn(x, 82, 110,
                erasing ? L.t("Draw a box...", "Trace...") : L.t("Erase zone", "Effacer zone"), "", () -> {
            erasing = !erasing;
            rebuildWidgets();
        }).tip(HudEraser.hooked ? L.t("Then draw a box: small drawings inside it are no longer shown.", "Trace ensuite un rectangle : les petits dessins à l'intérieur ne sont plus affichés.")
                : L.t("Zone eraser unavailable", "Effaceur indisponible")));
        addRenderableWidget(new Ui.Btn(x + 114, 82, 110, L.t("Undo zone", "Annuler zone"), "" + s.zones.size(), () -> {
            if (!s.zones.isEmpty()) s.zones.remove(s.zones.size() - 1);
            rebuildWidgets();
        }).tip(L.t("Remove the last erased zone.", "Supprimer la dernière zone effacée.")));
        addRenderableWidget(new Ui.Slider(x, 100, 110, L.t("Opacity", "Opacité"), e == null ? 1.0 : e.alpha, 0.1, 1.0,
                v -> s.element(selected).alpha = v, Ui::percent)
                .tip(L.t("Transparency of the selected element.", "Transparence de l'élément sélectionné.")));
        addRenderableWidget(new Ui.Btn(x + 114, 100, 110, L.t("Done", "Terminé"), "", () -> open(new ConfigScreen())).tip(L.t("Back to the menu.", "Retour au menu.")));
        addRenderableWidget(new Ui.Toggle(x, 118, 224, L.t("Preview of absent elements", "Aperçu des éléments absents"), s.editorPreview, () -> {
            s.editorPreview = !s.editorPreview;
            rebuildWidgets();
        }).tip(L.t("Draws an example of the selected element when it is not on screen, to place it in advance.",
                "Dessine un exemple de l'élément choisi quand il n'est pas à l'écran, pour le placer à l'avance.")));
    }

    private void step(int by) {
        select(ids.get(Math.floorMod(ids.indexOf(selected) + by, ids.size())));
    }

    private void select(String id) {
        selected = id;
        listing = false;
        rebuildWidgets();
    }

    private void hide() {
        Settings.get().setHidden(selected, !Settings.get().isHidden(selected));
        rebuildWidgets();
    }

    private void list(boolean show) {
        listing = show;
        scroll = 0;
        if (show) {
            listed = new ArrayList<>(ids);
            listed.sort(Comparator.comparing((String id) -> !visible(id)).thenComparing(HudPreview::name, String.CASE_INSENSITIVE_ORDER));
        }
        rebuildWidgets();
    }

    @Override
    public void removed() {
        HudPreview.forget();
        super.removed();
    }

    // ---- dessin ----

    /** Dessiné par le jeu en ce moment. La barre 1-9 verticale est la nôtre : elle n'est pas mesurée. */
    private static boolean visible(String id) {
        if (Settings.get().isHidden(id)) return false;
        return HudPreview.live(id) || id.equals(HudLayout.HOTBAR) || id.equals(HudLayout.CHAT);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        elements(g);
        write();
        float scale = (float) scale();
        g.pose().pushPose();
        // Devant les objets dessinés par l'interface du jeu.
        g.pose().translate(panelX(), panelY(), 300);
        g.pose().scale(scale, scale, 1f);
        if (drag == Drag.ELEMENT || drag == Drag.ZONE) {
            // Pendant le geste, le panneau s'efface : on voit tout ce qu'il cachait.
            g.renderOutline(0, 0, PANEL, panelHeight(), 0x60FFFFFF);
            g.pose().popPose();
            return;
        }
        int lx = (int) Math.floor(localX(mouseX)), ly = (int) Math.floor(localY(mouseY));
        panel(g, lx, ly);
        super.render(g, lx, ly, partialTick);
        g.pose().popPose();
    }

    /** Le fond de l'écran reste le jeu, sans voile. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    private void elements(GuiGraphics g) {
        for (String id : ids) {
            if (id.equals(selected) || !visible(id)) continue;
            outline(g, HudPreview.rect(id, width, height), 0x80FFFFFF);
        }
        if (Settings.get().editorPreview && !visible(selected)) HudPreview.draw(g, selected, width, height);
        outline(g, HudPreview.rect(selected, width, height), Ui.ORANGE);
        for (Settings.Zone z : HudEraser.zones()) {
            g.renderOutline((int) (z.ax * width + z.x), (int) (z.ay * height + z.y), (int) z.w, (int) z.h, 0xFFFF3030);
        }
        if (drag == Drag.ZONE) {
            g.renderOutline((int) Math.min(startX, endX), (int) Math.min(startY, endY),
                    (int) Math.abs(endX - startX), (int) Math.abs(endY - startY), 0xFFFF3030);
        }
    }

    private static void outline(GuiGraphics g, double[] r, int color) {
        g.renderOutline((int) r[0] - 1, (int) r[1] - 1, (int) Math.ceil(r[2]) + 2, (int) Math.ceil(r[3]) + 2, color);
    }

    /** Texte du bas : l'aide, ou pourquoi l'élément n'est pas visible. Recoupé seulement quand il change. */
    private void write() {
        String text;
        if (Settings.get().isHidden(selected)) text = L.t("You hid this element.", "Tu as masqué cet élément.");
        else if (visible(selected)) text = L.t("Drag to move, wheel to resize", "Glisser, molette pour la taille");
        else {
            text = HudPreview.when(selected);
            if (text.isEmpty()) text = L.t("Not on screen right now.", "Pas à l'écran en ce moment.");
        }
        if (text.equals(noted)) return;
        noted = text;
        note = Ui.split(text, PANEL - 24);
    }

    private void panel(GuiGraphics g, int mouseX, int mouseY) {
        int h = panelHeight();
        Ui.frame(g, 0, 0, PANEL, h);
        Ui.center(g, HudPreview.name(selected), PANEL / 2, 7, PANEL - 56, Ui.VALUE);
        Ui.center(g, selected.replace(':', ' '), PANEL / 2, 17, PANEL - 56, Ui.MUTED);
        // Trois traits : le titre s'attrape.
        for (int i = 0; i < 3; i++) g.fill(9, 9 + i * 4, 19, 10 + i * 4, Ui.ORANGE_LIGHT);
        if (!folded && listing) names(g, mouseX, mouseY);
        else if (!folded) {
            for (int i = 0; i < note.size(); i++) {
                FormattedCharSequence line = note.get(i);
                Ui.draw(g, line, (PANEL - Ui.width(line)) / 2, 137 + i * 10, Ui.TEXT);
            }
        }
        for (int i = 0; i < 3; i++) {
            int at = 4 + i * 3;
            for (int k = 0; k < at - 2; k++) g.fill(PANEL - 4 - k, h - 2 - at + k, PANEL - 3 - k, h - 1 - at + k, Ui.ORANGE_LIGHT);
        }
    }

    private void names(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < LIST_ROWS && scroll + i < listed.size(); i++) {
            String id = listed.get(scroll + i);
            int y = 48 + i * LIST_LINE;
            if (id.equals(selected) || row(mouseX, mouseY) == scroll + i) g.fill(8, y, PANEL - 14, y + LIST_LINE, Ui.HOVER);
            if (visible(id)) g.fill(11, y + 4, 15, y + 8, 0xFF4CDB6C);
            Ui.draw(g, HudPreview.name(id), 20, y + 2, Settings.get().isHidden(id) ? Ui.MUTED : id.equals(selected) ? Ui.VALUE : Ui.LABEL);
        }
        int all = listed.size() * LIST_LINE, shown = LIST_ROWS * LIST_LINE;
        Ui.scrollbar(g, PANEL - 11, 48, shown, scroll * LIST_LINE, all - shown);
    }

    /** Ligne de la liste sous la souris (repère du panneau), ou -1. */
    private int row(double x, double y) {
        if (!listing || x < 8 || x >= PANEL - 14 || y < 48 || y >= 48 + LIST_ROWS * LIST_LINE) return -1;
        int index = scroll + (int) (y - 48) / LIST_LINE;
        return index < listed.size() ? index : -1;
    }

    /** Les boutons sont dans le repère du panneau : l'infobulle suit la souris, pas eux. */
    @Override
    public void setTooltipForNextRenderPass(List<FormattedCharSequence> lines, ClientTooltipPositioner positioner, boolean override) {
        super.setTooltipForNextRenderPass(lines, DefaultTooltipPositioner.INSTANCE, override);
    }

    // ---- souris et clavier ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        startX = endX = mouseX;
        startY = endY = mouseY;
        if (overPanel(mouseX, mouseY)) {
            double lx = localX(mouseX), ly = localY(mouseY);
            if (super.mouseClicked(lx, ly, button) || button != 0) return true;
            int row = row(lx, ly);
            if (row >= 0) {
                Sfx.click();
                select(listed.get(row));
                return true;
            }
            fromX = panelX();
            fromY = panelY();
            fromScale = scale();
            drag = overCorner(mouseX, mouseY) ? Drag.CORNER : ly < TITLE ? Drag.PANEL : Drag.NONE;
            return true;
        }
        if (button != 0) return false;
        if (erasing) {
            drag = Drag.ZONE;
            return true;
        }
        if (!inside(selected, mouseX, mouseY)) {
            String found = pick(mouseX, mouseY);
            if (found == null) return true;
            select(found);
        }
        Settings.Element e = Settings.get().element(selected);
        fromX = e.dx;
        fromY = e.dy;
        fromRect = HudPreview.rect(selected, width, height);
        drag = Drag.ELEMENT;
        return true;
    }

    private boolean inside(String id, double x, double y) {
        double[] r = HudPreview.rect(id, width, height);
        return x >= r[0] - 2 && x <= r[0] + r[2] + 2 && y >= r[1] - 2 && y <= r[1] + r[3] + 2;
    }

    /** Le plus petit élément visible sous la souris : un grand ne cache pas ceux qu'il entoure. */
    private String pick(double x, double y) {
        String best = null;
        double size = Double.MAX_VALUE;
        for (String id : ids) {
            if (!visible(id) || !inside(id, x, y)) continue;
            double[] r = HudPreview.rect(id, width, height);
            if (r[2] * r[3] < size) {
                size = r[2] * r[3];
                best = id;
            }
        }
        return best;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        Settings s = Settings.get();
        endX = mouseX;
        endY = mouseY;
        switch (drag) {
            case NONE -> {
                return super.mouseDragged(localX(mouseX), localY(mouseY), button, dx / scale(), dy / scale());
            }
            case ELEMENT -> {
                Settings.Element e = s.element(selected);
                e.dx = fromX + keep(mouseX - startX, fromRect[0], fromRect[2], width) / width;
                e.dy = fromY + keep(mouseY - startY, fromRect[1], fromRect[3], height) / height;
            }
            case PANEL -> place(fromX + mouseX - startX, fromY + mouseY - startY);
            case CORNER -> resize(fromScale + (mouseX - startX) / PANEL, fromX, fromY);
            case ZONE -> {}
        }
        return true;
    }

    /** Déplacement limité pour qu'un bout de l'élément reste à l'écran. */
    private static double keep(double move, double at, double size, double screen) {
        double low = Math.min(0, GRIP - size - at), high = Math.max(0, screen - GRIP - at);
        return Math.max(low, Math.min(high, move));
    }

    /** Pose le coin haut gauche du panneau. */
    private void place(double x, double y) {
        Settings s = Settings.get();
        double roomX = width - PANEL * scale(), roomY = height - panelHeight() * scale();
        s.editorX = roomX <= 0 ? 0 : Math.max(0, Math.min(1, x / roomX));
        s.editorY = roomY <= 0 ? 0 : Math.max(0, Math.min(1, y / roomY));
    }

    private void resize(double scale, double x, double y) {
        Settings.get().editorScale = Math.max(0.5, Math.min(1.5, scale));
        place(x, y);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        Drag done = drag;
        drag = Drag.NONE;
        if (done == Drag.ZONE) {
            erasing = false;
            double x = Math.min(startX, endX), y = Math.min(startY, endY);
            double w = Math.abs(endX - startX), h = Math.abs(endY - startY);
            if (w >= 4 && h >= 4) {
                // L'ancre la plus proche garde la zone en place si la fenêtre change.
                double ax = x + w / 2 < width / 3.0 ? 0 : x + w / 2 > width * 2 / 3.0 ? 1 : 0.5;
                double ay = y + h / 2 < height / 3.0 ? 0 : y + h / 2 > height * 2 / 3.0 ? 1 : 0.5;
                Settings.get().zones.add(new Settings.Zone(ax, ay, x - ax * width, y - ay * height, w, h));
            }
            rebuildWidgets();
            return true;
        }
        return done != Drag.NONE || super.mouseReleased(localX(mouseX), localY(mouseY), button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (overPanel(mouseX, mouseY) && (listing || localY(mouseY) < TITLE)) {
            if (localY(mouseY) < TITLE) resize(scale() + scrollY * 0.05, panelX(), panelY());
            else scroll = Math.max(0, Math.min(listed.size() - LIST_ROWS, scroll - (int) Math.signum(scrollY) * 3));
            return true;
        }
        Settings.Element e = Settings.get().element(selected);
        e.scale = Math.max(0.4, Math.min(2.5, e.scale + scrollY * 0.05));
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_DELETE) {
            hide();
            return true;
        }
        if (listing && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            list(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
