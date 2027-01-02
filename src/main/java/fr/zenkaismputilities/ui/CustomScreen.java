package fr.zenkaismputilities.ui;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.menu.MenuMap;
import fr.zenkaismputilities.wheel.WheelLook;
import fr.zenkaismputilities.wheel.WheelSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

/** Customisation: themes earned with Legendary trophies, sounds and icons of the mod. */
public final class CustomScreen extends ZScreen {
    private static final int THEMES = 0, SOUNDS = 1, ICONS = 2, ROW = 16, LINE = 26;
    private static final String[] LOCK = {"..###..", ".#...#.", ".#...#.", "#######", "###.###", "###.###", "#######"},
            CHECK = {"......#", ".....##", "#...##.", "##.##..", ".###...", "..#...."};

    /** A row of icons: the menu, or a wheel. */
    private record Icons(String title, List<Icon> icons) {}

    private record Icon(String name, Supplier<String> get, Consumer<String> set) {}

    private static int tab;

    private final Screen parent;
    private Sfx.Slot slot = Sfx.Slot.WHEEL;
    private boolean confirming;
    private int scroll;
    private int w, h, left, top, bodyY, bodyH;
    // themes
    private int portrait, gridX, columns, cell;
    // sounds
    private List<String> sounds = List.of();
    private int listX, listW, rows;
    // icons
    private final List<Icons> lines = new ArrayList<>();
    private int iconX, iconStep;

    public CustomScreen(Screen parent) {
        super(L.t("Customize"));
        this.parent = parent;
    }

    public CustomScreen(Screen parent, int page) {
        this(parent);
        tab = page;
    }

    public static String clearName() {
        return L.t("See-through menus");
    }

    public static String clearTip() {
        return L.t("How much of the game you see behind the menus of the mod. 0%: as before. 100%: no veil at all, and light panels.");
    }

    public static String[] pages() {
        return new String[]{L.t("Themes"), L.t("Sounds"), L.t("Icons")};
    }

    @Override
    protected void init() {
        w = Math.min(430, width - 12);
        h = Math.min(272, height - 8);
        left = (width - w) / 2;
        top = (height - h) / 2;
        bodyY = top + 50;
        bodyH = h - 50 - 30;
        String[] names = pages();
        int each = (w - 28) / 3;
        for (int i = 0; i < 3; i++) {
            int index = i;
            addRenderableWidget(new Ui.Btn(left + 10 + i * (each + 4), top + 28, each, names[i], "", () -> {
                tab = index;
                scroll = 0;
                confirming = false;
                Sfx.quiet();
                rebuildWidgets();
            }).lit(tab == i));
        }
        int foot = top + h - 23;
        addRenderableWidget(new Ui.Btn(left + w - 90, foot, 80, L.t("Back"), "", this::onClose));
        addRenderableWidget(new Ui.Btn(left + w - 90 - 124, foot, 120, confirming ? L.t("Click again to confirm")
                : tab == THEMES ? L.t("Original theme") : tab == SOUNDS ? L.t("Original sounds")
                : L.t("Original menu"), "", this::reset));
        if (tab == THEMES) {
            LookSettings look = Settings.get().look;
            addRenderableWidget(new Ui.Slider(left + 10, bodyY - 2, w - 20, clearName(), look.menuClear, 0, 1, v -> look.menuClear = v,
                    Ui::percent).tip(clearTip()));
            bodyY += 20;
            bodyH -= 20;
            portrait = Math.min(Math.min(92, w / 4), bodyH * 140 / 232);
            gridX = left + 10 + portrait + 9;
            int room = left + w - 10 - gridX;
            columns = Math.min(6, room / 50);
            int count = (Theme.ALL.size() + columns - 1) / columns;
            cell = Math.min(50, (bodyH - 34) / count);
            if (minecraft.player != null) {
                addRenderableWidget(new Ui.Btn(left + 10, foot, Math.min(120, w - 232), L.t("Read my trophies"), "", () -> {
                    if (Trophies.ask()) return;
                    // Without an answer the first time: the player's command, which opens the server menu.
                    onClose();
                    minecraft.setScreen(null);
                    minecraft.player.connection.sendCommand("trophies");
                }).tip(L.t("Asks the server for your trophies again. If it does not answer, a second click opens /trophies.")));
            }
        } else if (tab == SOUNDS) {
            sounds = Sfx.choices();
            int half = (w - 28) * 45 / 100;
            listX = left + 10 + half + 8;
            listW = left + w - 10 - listX;
            rows = bodyH / ROW;
            scroll = Math.max(0, Math.min(scroll, sounds.size() - rows));
            int y = bodyY;
            for (Sfx.Slot place : Sfx.Slot.values()) {
                addRenderableWidget(new Ui.Btn(left + 10, y, half, place.label(), Sfx.name(Sfx.chosen(place)), () -> {
                    slot = place;
                    scroll = Math.max(0, sounds.indexOf(Sfx.chosen(place)) - rows / 2);
                    rebuildWidgets();
                }).lit(slot == place));
                y += 20;
            }
            Settings s = Settings.get();
            addRenderableWidget(new Ui.Slider(left + 10, y + 2, half, L.t("Volume"), s.look.soundVolume, 0, 1, v -> s.look.soundVolume = v,
                    Ui::percent)
                    .tip(L.t("Volume of the mod's sounds only. Release to hear it.")));
        } else {
            iconLines();
            rows = bodyH / LINE - 1;
            scroll = Math.max(0, Math.min(scroll, lines.size() - rows));
            iconX = left + 74;
            iconStep = Math.min(28, (w - 90) / MenuMap.BALLS);
        }
    }

    private void iconLines() {
        lines.clear();
        Settings s = Settings.get();
        List<Icon> menu = new ArrayList<>();
        for (int ball : MenuMap.order()) menu.add(new Icon(MenuMap.name(ball), () -> MenuMap.icon(ball), id -> MenuMap.icon(ball, id)));
        lines.add(new Icons("Menu", menu));
        for (int i = 0; i < s.wheel.wheels.size(); i++) {
            List<Icon> icons = new ArrayList<>();
            for (WheelSettings.Shortcut shortcut : s.wheel.wheels.get(i)) {
                if (icons.size() < WheelSettings.MAX_SHORTCUTS)
                    icons.add(new Icon(shortcut.label, () -> shortcut.icon, id -> shortcut.icon = id));
            }
            if (!icons.isEmpty()) lines.add(new Icons(L.t("Wheel %s").formatted(i + 1), icons));
        }
    }

    /** In two clicks; only the tab displayed. */
    private void reset() {
        Settings s = Settings.get();
        if (confirming) {
            if (tab == THEMES) {
                s.look.theme = "";
                s.look.menuClear = new LookSettings().menuClear;
            } else if (tab == SOUNDS) {
                s.look.sounds.clear();
                s.look.soundVolume = new Settings().look.soundVolume;
            } else {
                s.look.tabIcons.clear();
                s.menu.ballOrder.clear();
                s.menu.toolOrder.clear();
            }
            Theme.refresh();
        }
        confirming = !confirming;
        rebuildWidgets();
    }

    // ------------------------------------------------------------------ mouse

    private int themeAt(double mx, double my) {
        if (mx < gridX || my < bodyY) return -1;
        int column = (int) (mx - gridX) / cell, row = (int) (my - bodyY) / cell, index = row * columns + column;
        return column < columns && index < Theme.ALL.size() ? index : -1;
    }

    private int soundAt(double mx, double my) {
        if (mx < listX || mx >= listX + listW - 6 || my < bodyY) return -1;
        int row = (int) (my - bodyY) / ROW;
        return row < rows && row + scroll < sounds.size() ? row + scroll : -1;
    }

    private Icon iconAt(double mx, double my) {
        if (mx < iconX || my < bodyY) return null;
        int column = (int) (mx - iconX) / iconStep, row = (int) (my - bodyY) / LINE;
        if (row >= rows || row + scroll >= lines.size()) return null;
        List<Icon> icons = lines.get(row + scroll).icons();
        return column < icons.size() ? icons.get(column) : null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;
        if (tab == THEMES) {
            int index = themeAt(mx, my);
            if (index < 0) return false;
            String id = Theme.ALL.get(index).id();
            // Locked: its condition is already shown on hover.
            if (!Trophies.owned(id)) return true;
            Sfx.click();
            Settings.get().look.theme = id;
            Theme.refresh();
            if (id.equals(Theme.CUSTOM)) open(new ColorScreen(this));
        } else if (tab == SOUNDS) {
            int index = soundAt(mx, my);
            if (index < 0) return false;
            String id = sounds.get(index);
            Sfx.preview(slot, id);
            // The speaker only plays the sound.
            if (mx < listX + 18) return true;
            Sfx.choose(slot, id);
            rebuildWidgets();
        } else {
            Icon icon = iconAt(mx, my);
            if (icon == null) return false;
            Sfx.click();
            open(new IconPicker(this, icon.get().get(), icon.set()));
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        int count = tab == SOUNDS ? sounds.size() : tab == ICONS ? lines.size() : 0;
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), count - rows));
        return true;
    }

    @Override
    public void removed() {
        Sfx.quiet();
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, w, h);
        Ui.banner(g, width / 2, top + 7, w - 40, L.t("Customize"));
        if (tab == THEMES) themes(g, mouseX, mouseY);
        else if (tab == SOUNDS) sounds(g, mouseX, mouseY);
        else icons(g, mouseX, mouseY);
    }

    private void themes(GuiGraphics g, int mouseX, int mouseY) {
        int over = themeAt(mouseX, mouseY), selected = Theme.index(), size = cell - 4;
        int shown = over >= 0 ? over : selected;
        Theme.portrait(g, shown, left + 10, bodyY, portrait);
        if (minecraft.player != null) {
            g.pose().pushPose();
            g.pose().translate(left + 10 + portrait / 2f, bodyY + portrait * 232 / 140f * 0.6f, 0);
            WheelLook.player(g, portrait * 34 / 100, portrait * 40 / 100);
            g.pose().popPose();
            g.flush();
        }
        for (int i = 0; i < Theme.ALL.size(); i++) {
            int x = gridX + i % columns * cell, y = bodyY + i / columns * cell;
            Theme.card(g, i, x, y, size);
            boolean owned = Trophies.owned(Theme.ALL.get(i).id());
            if (!owned) {
                g.fill(x, y, x + size, y + size, 0xB0000000);
                Ui.sprite(g, LOCK, x + size - 13, y + size - 13, 0xFFC9C3B8);
            }
            if (i == selected) {
                g.renderOutline(x - 1, y - 1, size + 2, size + 2, Ui.ORANGE_LIGHT);
                g.fill(x + size - 13, y + size - 12, x + size, y + size, Ui.ORANGE);
                Ui.sprite(g, CHECK, x + size - 10, y + size - 9, 0xFFFFFFFF);
            } else if (i == over) g.renderOutline(x - 1, y - 1, size + 2, size + 2, owned ? Ui.ORANGE : Ui.MUTED);
        }
        int y = bodyY + (Theme.ALL.size() + columns - 1) / columns * cell + 2, room = left + w - 10 - gridX;
        g.fill(gridX, y, gridX + room, y + 1, Ui.LINE);
        String id = Theme.ALL.get(shown).id();
        Trophies.Info info = Trophies.info(id);
        boolean owned = Trophies.owned(id);
        Ui.draw(g, !owned && info != null && info.secret() ? "???" : Trophies.name(id), gridX, y + 5, Ui.VALUE);
        String text;
        if (id.isEmpty()) text = L.t("The mod's own theme, for everyone.");
        else if (id.equals(Theme.CUSTOM)) text = L.t("The mod's theme in the color or gradient of your choice. Click to change it.");
        else if (owned) text = L.t("Unlocked with your Legendary trophy.");
        else if (info == null) text = Trophies.synced() ? L.t("Locked: Legendary trophy to earn.")
                : L.t("Locked. Already earned? Click Read my trophies.");
        else if (info.secret()) text = L.t("Secret trophy.");
        else text = info.goal() + "  " + Math.min(info.progress(), info.max()) + " / " + info.max();
        int line = y + 17;
        for (FormattedCharSequence part : Ui.split(text, room)) {
            if (line + 9 > bodyY + bodyH + 4) break;
            Ui.draw(g, part, gridX, line, owned ? Ui.LABEL : Ui.MUTED);
            line += 10;
        }
    }

    private void sounds(GuiGraphics g, int mouseX, int mouseY) {
        int y = bodyY + Sfx.Slot.values().length * 20 + 24, half = listX - 8 - left - 10;
        for (String text : new String[]{L.t("Click a name to choose it."),
                L.t("Click the speaker to only listen.")}) {
            for (FormattedCharSequence part : Ui.split(text, half)) {
                Ui.draw(g, part, left + 11, y, Ui.MUTED);
                y += 10;
            }
        }
        int over = soundAt(mouseX, mouseY);
        String chosen = Sfx.chosen(slot);
        g.fill(listX - 2, bodyY - 2, listX + listW, bodyY + rows * ROW + 2, 0x60000000);
        for (int i = 0; i < rows && i + scroll < sounds.size(); i++) {
            String id = sounds.get(i + scroll);
            int ry = bodyY + i * ROW;
            boolean on = id.equals(chosen), hover = i + scroll == over;
            if (on || hover) g.fill(listX, ry, listX + listW - 6, ry + ROW - 1, on ? Ui.ORANGE_DARK : Ui.ROW);
            if (!id.equals(Sfx.NONE)) speaker(g, listX + 5, ry + 3, hover && mouseX < listX + 18 ? Ui.VALUE : Ui.LABEL);
            Ui.draw(g, Sfx.name(id), listX + 20, ry + 4, on ? Ui.TEXT : Ui.LABEL);
            if (on) Ui.sprite(g, CHECK, listX + listW - 18, ry + 5, 0xFFFFFFFF);
        }
        Ui.scrollbar(g, listX + listW - 4, bodyY, rows * ROW, scroll * ROW, (sounds.size() - rows) * ROW);
    }

    private static void speaker(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y + 3, x + 2, y + 6, color);
        g.fill(x + 2, y + 2, x + 3, y + 7, color);
        g.fill(x + 3, y + 1, x + 4, y + 8, color);
        g.fill(x + 4, y, x + 5, y + 9, color);
        g.fill(x + 6, y + 3, x + 7, y + 6, color);
        g.fill(x + 8, y + 1, x + 9, y + 8, color);
    }

    private void icons(GuiGraphics g, int mouseX, int mouseY) {
        Icon over = iconAt(mouseX, mouseY);
        for (int i = 0; i < rows && i + scroll < lines.size(); i++) {
            Icons row = lines.get(i + scroll);
            int y = bodyY + i * LINE;
            Ui.draw(g, row.title(), left + 12, y + 7, Ui.SECTION);
            for (int k = 0; k < row.icons().size(); k++) {
                Icon icon = row.icons().get(k);
                int x = iconX + k * iconStep;
                g.fill(x, y, x + 20, y + 20, icon == over ? Ui.ORANGE : Ui.LINE);
                g.fill(x + 1, y + 1, x + 19, y + 19, Ui.ROW);
                Ui.drawIcon(g, icon.get().get(), x + 2, y + 2);
            }
        }
        Ui.scrollbar(g, left + w - 11, bodyY, rows * LINE, scroll * LINE, (lines.size() - rows) * LINE);
        Ui.center(g, over != null ? over.name() : L.t("Click an icon to change it."),
                width / 2, bodyY + bodyH - 12, w - 24, over != null ? Ui.VALUE : Ui.MUTED);
    }
}
