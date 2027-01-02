package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.client.gui.overlay.GuiOverlayManager;
import net.minecraftforge.client.gui.overlay.NamedGuiOverlay;
import org.lwjgl.glfw.GLFW;

/**
 * Drag to move, wheel for the size, Delete to hide, areas to erase. The panel moves by its title and grows by its corner: its buttons are
 * placed in its own space, scaled when drawn.
 */
public final class HudEditor extends ZScreen {
    private static final int PANEL = 240, TITLE = 26, LIST_ROWS = 9, LIST_LINE = 12;
    /** Width of an element that always stays on screen: it can be caught again. */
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
    /** At the start of the gesture: offset and area of the element, or place and size of the panel. */
    private double fromX, fromY, fromScale;
    private double[] fromRect;
    private List<FormattedCharSequence> note = List.of();
    private String noted = "";

    public HudEditor() {
        super(L.t("Interface editor"));
        for (NamedGuiOverlay overlay : GuiOverlayManager.getOverlays()) {
            String id = overlay.id().toString();
            if (!HudPreview.IGNORED.contains(id)) ids.add(id);
        }
        ZenkaiSMPUtilities.LOGGER.info("HUD elements: {}", ids);
    }

    // ---- panel ----

    private double scale() {
        return Settings.get().hud.editorScale;
    }

    private int panelHeight() {
        if (folded) return TITLE + 2;
        return listing ? 48 + LIST_ROWS * LIST_LINE + 8 : 138 + note.size() * 10 + 4;
    }

    private double panelX() {
        return Math.max(0, width - PANEL * scale()) * Settings.get().hud.editorX;
    }

    private double panelY() {
        return Math.max(0, height - panelHeight() * scale()) * Settings.get().hud.editorY;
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
        HudPreview.on(true);
        if (!ids.contains(selected)) selected = ids.get(0);
        addRenderableWidget(new Ui.Btn(PANEL - 21, 5, 16, folded ? "+" : "-", "", () -> {
            folded = !folded;
            listing = false;
            rebuildWidgets();
        }).tip(folded ? L.t("Open the panel again.")
                : L.t("Fold the panel to see behind it.")));
        if (folded) return;
        int x = 8;
        addRenderableWidget(new Ui.Btn(x, 28, 20, "<", "", () -> step(-1)).tip(L.t("Previous element.")));
        addRenderableWidget(new Ui.Btn(x + 204, 28, 20, ">", "", () -> step(1)).tip(L.t("Next element.")));
        if (listing) {
            addRenderableWidget(new Ui.Btn(x + 24, 28, 176, L.t("Back"), "", () -> list(false)));
            return;
        }
        Settings s = Settings.get();
        String id = selected;
        HudSettings.Element e = s.hud.layout.get(id);
        addRenderableWidget(new Ui.Btn(x + 24, 28, 176, L.t("All elements"), "" + ids.size(), () -> list(true))
                .tip(L.t("Choose an element by its name. The ones on screen come first.")));
        addRenderableWidget(new Ui.Slider(x, 46, 110, L.t("Size"), e == null ? 1.0 : e.scale, 0.4, 2.5,
                v -> s.hud.element(selected).scale = v, Ui::percent).tip(L.t("Size of the selected element.")));
        addRenderableWidget(new Ui.Btn(x + 114, 46, 110,
                s.hud.isHidden(id) ? L.t("Show") : L.t("Hide"), "", this::hide)
                .tip(L.t("Show or hide the selected element (Delete key).")));
        String[] anchors = {L.t("top left"), L.t("top"), L.t("top right"),
                L.t("left"), L.t("center"), L.t("right"),
                L.t("bottom left"), L.t("bottom"), L.t("bottom right")};
        String anchor = e == null || e.anchor < 0 ? "auto" : anchors[e.anchor];
        addRenderableWidget(new Ui.Btn(x, 64, 110, L.t("Anchor"), anchor, () -> {
            HudSettings.Element el = s.hud.element(selected);
            el.anchor = el.anchor >= 8 ? -1 : el.anchor + 1;
            rebuildWidgets();
        }).tip(L.t("Screen point the element stays attached to when the window changes size.")));
        addRenderableWidget(new Ui.Btn(x + 114, 64, 110, L.t("Reset this"), "", () -> {
            s.hud.layout.remove(selected);
            rebuildWidgets();
        }).tip(L.t("Put this element back in its original place and size.")));
        addRenderableWidget(new Ui.Btn(x, 82, 110,
                erasing ? L.t("Draw a box...") : L.t("Erase zone"), "", () -> {
            erasing = !erasing;
            rebuildWidgets();
        }).tip(HudEraser.hooked() ? L.t("Then draw a box: small drawings inside it are no longer shown.")
                : L.t("Zone eraser unavailable")));
        addRenderableWidget(new Ui.Btn(x + 114, 82, 110, L.t("Undo zone"), "" + s.hud.zones.size(), () -> {
            if (!s.hud.zones.isEmpty()) s.hud.zones.remove(s.hud.zones.size() - 1);
            rebuildWidgets();
        }).tip(L.t("Remove the last erased zone.")));
        addRenderableWidget(new Ui.Slider(x, 100, 110, L.t("Opacity"), e == null ? 1.0 : e.alpha, 0.1, 1.0,
                v -> s.hud.element(selected).alpha = v, Ui::percent)
                .tip(L.t("Transparency of the selected element.")));
        addRenderableWidget(new Ui.Btn(x + 114, 100, 110, L.t("Done"), "", () -> open(ConfigScreen.back())).tip(L.t("Back to the menu.")));
        addRenderableWidget(new Ui.Toggle(x, 118, 224, L.t("Preview of absent elements"), s.hud.editorPreview, () -> {
            s.hud.editorPreview = !s.hud.editorPreview;
            rebuildWidgets();
        }).tip(L.t("Draws an example of the selected element when it is not on screen, to place it in advance.")));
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
        Settings.get().hud.setHidden(selected, !Settings.get().hud.isHidden(selected));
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

    // ---- drawing ----

    /** Currently drawn by the game. The vertical hotbar is ours: it is not measured. */
    private static boolean visible(String id) {
        if (Settings.get().hud.isHidden(id)) return false;
        return HudPreview.live(id) || id.equals(HudLayout.HOTBAR) || id.equals(HudLayout.CHAT);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        elements(g);
        write();
        float scale = (float) scale();
        g.pose().pushPose();
        // In front of the items drawn by the game interface.
        g.pose().translate(panelX(), panelY(), 300);
        g.pose().scale(scale, scale, 1f);
        if (drag == Drag.ELEMENT || drag == Drag.ZONE) {
            // During the gesture, the panel fades: everything it was hiding is visible.
            g.renderOutline(0, 0, PANEL, panelHeight(), 0x60FFFFFF);
            g.pose().popPose();
            return;
        }
        int lx = (int) Math.floor(localX(mouseX)), ly = (int) Math.floor(localY(mouseY));
        panel(g, lx, ly);
        super.render(g, lx, ly, partialTick);
        g.pose().popPose();
    }

    /** The background of the screen stays the game, without a veil. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    private void elements(GuiGraphics g) {
        for (String id : ids) {
            if (id.equals(selected) || !visible(id)) continue;
            outline(g, HudPreview.rect(id, width, height), 0x80FFFFFF);
        }
        if (Settings.get().hud.editorPreview && !visible(selected)) HudPreview.draw(g, selected, width, height);
        outline(g, HudPreview.rect(selected, width, height), Ui.ORANGE);
        for (HudSettings.Zone z : HudEraser.zones()) {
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

    /** Bottom text: the help, or why the element is not visible. Only split again when it changes. */
    private void write() {
        String text;
        if (Settings.get().hud.isHidden(selected)) text = L.t("You hid this element.");
        else if (visible(selected)) text = L.t("Drag to move, wheel to resize");
        else {
            text = HudPreview.when(selected);
            if (text.isEmpty()) text = L.t("Not on screen right now.");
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
        // Three lines: the title can be grabbed.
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
            Ui.draw(g, HudPreview.name(id), 20, y + 2, Settings.get().hud.isHidden(id) ? Ui.MUTED : id.equals(selected) ? Ui.VALUE
                    : Ui.LABEL);
        }
        int all = listed.size() * LIST_LINE, shown = LIST_ROWS * LIST_LINE;
        Ui.scrollbar(g, PANEL - 11, 48, shown, scroll * LIST_LINE, all - shown);
    }

    /** List row under the mouse (panel space), or -1. */
    private int row(double x, double y) {
        if (!listing || x < 8 || x >= PANEL - 14 || y < 48 || y >= 48 + LIST_ROWS * LIST_LINE) return -1;
        int index = scroll + (int) (y - 48) / LIST_LINE;
        return index < listed.size() ? index : -1;
    }

    /** The buttons are in the panel space: the tooltip follows the mouse, they do not. */
    @Override
    public void setTooltipForNextRenderPass(List<FormattedCharSequence> lines, ClientTooltipPositioner positioner, boolean override) {
        super.setTooltipForNextRenderPass(lines, DefaultTooltipPositioner.INSTANCE, override);
    }

    // ---- mouse and keyboard ----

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
        HudSettings.Element e = Settings.get().hud.element(selected);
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

    /** The smallest visible element under the mouse: a large one does not hide those it surrounds. */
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
                HudSettings.Element e = s.hud.element(selected);
                e.dx = fromX + keep(mouseX - startX, fromRect[0], fromRect[2], width) / width;
                e.dy = fromY + keep(mouseY - startY, fromRect[1], fromRect[3], height) / height;
            }
            case PANEL -> place(fromX + mouseX - startX, fromY + mouseY - startY);
            case CORNER -> resize(fromScale + (mouseX - startX) / PANEL, fromX, fromY);
            case ZONE -> {}
        }
        return true;
    }

    /** Movement limited so that part of the element stays on screen. */
    private static double keep(double move, double at, double size, double screen) {
        double low = Math.min(0, GRIP - size - at), high = Math.max(0, screen - GRIP - at);
        return Math.max(low, Math.min(high, move));
    }

    /** Sets the top left corner of the panel. */
    private void place(double x, double y) {
        Settings s = Settings.get();
        double roomX = width - PANEL * scale(), roomY = height - panelHeight() * scale();
        s.hud.editorX = roomX <= 0 ? 0 : Math.max(0, Math.min(1, x / roomX));
        s.hud.editorY = roomY <= 0 ? 0 : Math.max(0, Math.min(1, y / roomY));
    }

    private void resize(double scale, double x, double y) {
        Settings.get().hud.editorScale = Math.max(0.5, Math.min(1.5, scale));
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
                // The closest anchor keeps the area in place when the window changes.
                double ax = x + w / 2 < width / 3.0 ? 0 : x + w / 2 > width * 2 / 3.0 ? 1 : 0.5;
                double ay = y + h / 2 < height / 3.0 ? 0 : y + h / 2 > height * 2 / 3.0 ? 1 : 0.5;
                Settings.get().hud.zones.add(new HudSettings.Zone(ax, ay, x - ax * width, y - ay * height, w, h));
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
        HudSettings.Element e = Settings.get().hud.element(selected);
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
