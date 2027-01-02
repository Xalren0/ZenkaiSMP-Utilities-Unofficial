package fr.zenkaismputilities.market;

import fr.zenkaismputilities.ui.ZScreen;
import net.minecraft.client.gui.GuiGraphics;

/** Base of the pages made of a grid of cards, like the market of the server: one scroll bar, held with the mouse or moved with the wheel. */
public abstract class GridScreen extends ZScreen {
    private static final int BAR = 6, NOTCH = 38;

    protected int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, countRight;
    /** Where the grid is, and where it is going: it slides. */
    protected float scroll, target;
    private boolean dragging;
    private long last = System.nanoTime();

    protected GridScreen(String title) {
        super(title);
    }

    /** Height of the cards below the grid, 0 when everything is visible. */
    protected abstract int maxScroll();

    /** Seconds since the last frame, once the grid has moved. */
    protected final float glide() {
        long now = System.nanoTime();
        float seconds = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        scroll += (target - scroll) * Math.min(1f, seconds * 18f);
        if (Math.abs(target - scroll) < 0.5f) scroll = target;
        return seconds;
    }

    private int thumb() {
        return Math.max(12, gridH * gridH / (gridH + maxScroll()));
    }

    private void dragTo(double my) {
        int thumb = thumb();
        double part = (my - gridY - thumb / 2.0) / Math.max(1, gridH - thumb);
        target = scroll = (float) (Math.max(0, Math.min(1, part)) * maxScroll());
    }

    /** True for a click on the scroll bar, which follows the mouse from then on. */
    protected final boolean grab(double mx, double my) {
        if (maxScroll() <= 0 || mx < gridX + gridW - BAR - 1 || mx >= gridX + gridW + 2 || my < gridY || my >= gridY + gridH) return false;
        dragging = true;
        dragTo(my);
        return true;
    }

    protected final void bar(GuiGraphics g) {
        int max = maxScroll();
        if (max <= 0) return;
        int thumb = thumb(), bx = gridX + gridW - BAR, ty = gridY + Math.round((gridH - thumb) * Math.min(1f, scroll / max));
        g.fill(bx, gridY, bx + BAR, gridY + gridH, 0x78000000 | Market.LINE & 0xFFFFFF);
        g.fill(bx, ty, bx + BAR, ty + thumb, Market.THUMB);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
        dragTo(my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        target = Math.max(0, Math.min(maxScroll(), target - (float) scrollY * NOTCH));
        return true;
    }
}
