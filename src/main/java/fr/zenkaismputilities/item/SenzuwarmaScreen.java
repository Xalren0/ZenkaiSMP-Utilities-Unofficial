package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.ZScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Choice of the Senzuwarma: the five wraps, then the plain bean. Opened once with 3.0, then from the Skins tab. */
public final class SenzuwarmaScreen extends ZScreen {
    /** Order on the page: the plain bean comes last. */
    private static final int[] ORDER = {1, 2, 3, 4, 5, 0};
    private static final int COLUMNS = 3, GAP = 6;

    private final Screen parent;
    /** The player may still be clicking in the game: their first clicks do not count. */
    private final long opened = System.currentTimeMillis();
    private int left, top, w, h, cardW, cardH;

    public SenzuwarmaScreen(Screen parent) {
        super("Senzuwarma");
        this.parent = parent;
    }

    @Override
    protected void init() {
        w = Math.min(400, width - 20);
        h = Math.min(272, height - Market.ABOVE - Market.BELOW - 2);
        left = (width - w) / 2;
        top = Market.ABOVE + Math.max(0, (height - Market.ABOVE - Market.BELOW - h) / 2);
        cardW = (w - 24 - GAP * (COLUMNS - 1)) / COLUMNS;
        cardH = (h - 66 - GAP) / 2;
        addRenderableWidget(new Market.Button(width / 2 - 64, top + h - 25, 128, 18, () -> L.t("Done"),
                this::onClose).look(Market.Look.GOLD));
    }

    private int cardX(int i) {
        return left + 12 + i % COLUMNS * (cardW + GAP);
    }

    private int cardY(int i) {
        return top + 34 + i / COLUMNS * (cardH + GAP);
    }

    private int over(double mx, double my) {
        for (int i = 0; i < ORDER.length; i++) {
            if (mx >= cardX(i) && mx < cardX(i) + cardW && my >= cardY(i) && my < cardY(i) + cardH) return i;
        }
        return -1;
    }

    private void pick(int i) {
        Settings.get().wardrobe.senzuwarmaPick = ORDER[i];
        Sfx.click();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (System.currentTimeMillis() - opened < 350) return true;
        int i = button == 0 ? over(mx, my) : -1;
        if (i < 0) return super.mouseClicked(mx, my, button);
        pick(i);
        return true;
    }

    /** Arrows too: the page can be used without the mouse. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int step = switch (keyCode) {
            case GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_RIGHT -> 1;
            case GLFW.GLFW_KEY_UP -> -COLUMNS;
            case GLFW.GLFW_KEY_DOWN -> COLUMNS;
            default -> 0;
        };
        if (step == 0) return super.keyPressed(keyCode, scanCode, modifiers);
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] != Settings.get().wardrobe.senzuwarmaPick) continue;
            if (i + step >= 0 && i + step < ORDER.length) pick(i + step);
            break;
        }
        return true;
    }

    /** Closed by the player: the choice shown is theirs, and the page no longer opens by itself. */
    @Override
    public void onClose() {
        Settings.get().wardrobe.senzuwarmaAsked = true;
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        g.fill(0, 0, width, height, Theme.veil(0xB4000000));
        Market.frame(g, left, top, w, h, "Senzuwarma");
        Market.center(g, L.t("Choose your Senzu: the other players of the mod will see it in your hands."), width / 2, top + 18, w - 24,
                Market.SOFT);
        int over = over(mouseX, mouseY);
        for (int i = 0; i < ORDER.length; i++) {
            int x = cardX(i), y = cardY(i);
            boolean mine = Settings.get().wardrobe.senzuwarmaPick == ORDER[i];
            Market.box(g, x, y, cardW, cardH, mine ? Market.PICKED : i == over ? Market.HOVER : Market.CARD,
                    mine ? Market.GOLD : Market.EDGE);
            Market.center(g, Senzuwarma.title(ORDER[i]), x + cardW / 2, y + cardH - 13, cardW - 8, mine ? Market.GOLD_LIGHT : Market.TEXT);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int size = Math.max(16, Math.min(cardH - 20, cardW - 16));
        for (int i = 0; i < ORDER.length; i++) {
            Senzuwarma.draw(g, ORDER[i], cardX(i) + (cardW - size) / 2f, cardY(i) + 3 + (cardH - 18 - size) / 2f, size);
        }
    }
}
