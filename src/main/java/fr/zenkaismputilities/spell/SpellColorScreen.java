package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.ColorScreen;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.wheel.WheelSkin;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;

/** Colour of each technique of the wheel: equipped techniques on the left, shades in the middle, the real wheel on the right. */
public final class SpellColorScreen extends ZScreen {
    private static final int W = 400, H = 226, ROW = 18, LIST = 124;

    private final Screen parent;
    private final List<Spell> spells = SpellBook.equipped();
    private int chosen, left, top;
    private float[] hsv = {0, 1, 1};
    private EditBox code;
    /** Area held by the mouse: 0 the square, 1 the hue bar, -1 nothing. */
    private int held = -1;
    private boolean typing;

    public SpellColorScreen(Screen parent) {
        super(L.t("Color of each spell"));
        this.parent = parent;
        read();
    }

    /** Position of the technique on the wheel: the menu theme may be a gradient. */
    private int shown(int i) {
        Settings s = Settings.get();
        return spells.get(i).color(s, WheelSkin.look(s.spell.spellPaint), Math.toRadians(i * 360.0 / spells.size()));
    }

    private void read() {
        if (!spells.isEmpty()) hsv = ColorScreen.toHsv(shown(chosen));
    }

    private void set(int rgb) {
        Settings.get().spell.spellColors.put(spells.get(chosen).id, rgb & 0xFFFFFF);
        if (!typing) code.setValue("%06X".formatted(rgb & 0xFFFFFF));
    }

    private int pickX() {
        return left + LIST + 24;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        Settings s = Settings.get();
        addRenderableWidget(new Ui.Btn(left + W - 92, top + H - 24, 80, L.t("Done"), "", this::onClose));
        if (spells.isEmpty()) return;
        code = Ui.input(pickX() + 12, top + 43 + ColorScreen.SQUARE + 4, 54, 14, L.t("Color code"), 7);
        code.setValue("%06X".formatted(shown(chosen)));
        code.setResponder(text -> {
            String typed = text.startsWith("#") ? text.substring(1) : text;
            if (typing || !typed.matches("[0-9a-fA-F]{6}")) return;
            int rgb = Integer.parseInt(typed, 16);
            if (rgb == shown(chosen)) return;
            hsv = ColorScreen.toHsv(rgb);
            typing = true;
            set(rgb);
            typing = false;
        });
        addRenderableWidget(code);
        addRenderableWidget(new Ui.Btn(pickX() - 4, top + 43 + ColorScreen.SQUARE + 24, 112, L.t("Its own color"), "", () -> {
            s.spell.spellColors.remove(spells.get(chosen).id);
            read();
            rebuildWidgets();
        }).tip(L.t("This spell follows the colors of the wheel again.")));
        addRenderableWidget(new Ui.Btn(left + 12, top + H - 24, 124, L.t("Reset every spell"), "", () -> {
            for (Spell spell : spells) s.spell.spellColors.remove(spell.id);
            read();
            rebuildWidgets();
        }).tip(L.t("Only the spells of this list.")));
    }

    private int rowAt(double mx, double my) {
        int i = (int) Math.floor((my - top - 34) / ROW);
        return mx >= left + 12 && mx < left + 12 + LIST && i >= 0 && i < spells.size() ? i : -1;
    }

    private boolean drag(double mx, double my) {
        if (held < 0) return false;
        float down = (float) Mth.clamp((my - top - 43) / ColorScreen.SQUARE, 0, 1);
        if (held == 1) hsv[0] = Math.min(down, 0.999f);
        else {
            hsv[1] = (float) Mth.clamp((mx - pickX()) / ColorScreen.SQUARE, 0, 1);
            hsv[2] = 1 - down;
        }
        set(Mth.hsvToRgb(hsv[0], hsv[1], hsv[2]));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        if (button != 0 || spells.isEmpty()) return false;
        int row = rowAt(mx, my);
        if (row >= 0) {
            chosen = row;
            Sfx.click();
            read();
            rebuildWidgets();
            return true;
        }
        int x = pickX(), size = ColorScreen.SQUARE;
        if (my < top + 43 || my >= top + 43 + size || mx < x || mx >= x + size + 4 + ColorScreen.BAR) return false;
        held = mx >= x + size + 2 ? 1 : 0;
        return drag(mx, my);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return drag(mx, my) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        held = -1;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("Color of each spell"));
        if (spells.isEmpty()) {
            Ui.center(g, L.t("Join the server with techniques in your DragonMineZ slots."),
                    width / 2, top + H / 2 - 4, W - 40, Ui.TEXT);
            return;
        }
        int over = rowAt(mouseX, mouseY);
        for (int i = 0; i < spells.size(); i++) {
            int x = left + 12, y = top + 34 + i * ROW;
            g.fill(x, y, x + LIST, y + ROW - 2, i == chosen ? Ui.ORANGE_DARK : i == over ? 0x40FFFFFF : 0x60000000);
            g.fill(x + 3, y + 3, x + 13, y + 13, 0xFF000000);
            g.fill(x + 4, y + 4, x + 12, y + 12, 0xFF000000 | shown(i));
            Ui.center(g, spells.get(i).name, x + 16 + (LIST - 18) / 2, y + 4, LIST - 22, Ui.TEXT);
        }
        int x = pickX(), y = top + 43, size = ColorScreen.SQUARE;
        Ui.center(g, spells.get(chosen).name, x + 52, y - 12, 108, Ui.SECTION);
        ColorScreen.square(g, hsv, x, y);
        g.fill(x, y + size + 5, x + 9, y + size + 17, 0xFF000000);
        g.fill(x + 1, y + size + 6, x + 8, y + size + 16, 0xFF000000 | shown(chosen));
        int from = x + size + ColorScreen.BAR + 14, room = left + W - 10 - from;
        g.pose().pushPose();
        g.pose().translate(from + room / 2f, top + 104, 0);
        g.pose().scale(room / 196f, room / 196f, 1f);
        SpellView.draw(g, spells, chosen, 1, 0, 0, false, System.currentTimeMillis());
        g.pose().popPose();
    }
}
