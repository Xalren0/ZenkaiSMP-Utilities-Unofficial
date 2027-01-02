package fr.zenkaismputilities.body;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.util.Mth;

/** Any color, with three sliders that show what they give: hue, saturation, brightness. */
final class Mixer {
    static final int ROWS = 3, ROW = 18;
    private static final int LABEL = 62, KNOB = 3;

    /** Kept here: a gray no longer has a hue. */
    private final float[] hsv = {0, 1, 1};

    void start(int rgb) {
        float[] now = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        System.arraycopy(now, 0, hsv, 0, 3);
    }

    private static int rgb(float hue, float saturation, float brightness) {
        return Mth.hsvToRgb(Math.min(hue, 0.9999f), saturation, brightness) & 0xFFFFFF;
    }

    /** held: once, when a slider is taken. set: at each move. */
    void add(Consumer<AbstractWidget> to, int x, int y, int w, Runnable held, IntConsumer set) {
        String[] names = {L.t("Hue"), L.t("Saturation"), L.t("Brightness")};
        for (int i = 0; i < ROWS; i++) to.accept(new Row(x, y + i * ROW, w, names[i], i, held, set));
    }

    private final class Row extends AbstractWidget {
        private final int part;
        private final Runnable held;
        private final IntConsumer set;
        private final String name;

        private Row(int x, int y, int w, String name, int part, Runnable held, IntConsumer set) {
            super(x, y, w, 16, Ui.text(name));
            this.name = name;
            this.part = part;
            this.held = held;
            this.set = set;
        }

        private int from() {
            return getX() + LABEL;
        }

        private int room() {
            return getWidth() - LABEL - 4;
        }

        private void put(double mouseX) {
            hsv[part] = (float) Mth.clamp((mouseX - from()) / room(), 0, 1);
            // On black or on a gray, the hue alone would change nothing.
            if (part == 0 && (hsv[1] < 0.25f || hsv[2] < 0.25f)) hsv[1] = hsv[2] = 0.9f;
            set.accept(rgb(hsv[0], hsv[1], hsv[2]));
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            held.run();
            put(mouseX);
        }

        @Override
        protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
            put(mouseX);
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            Sfx.click();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Ui.flatRow(g, getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused());
            Ui.draw(g, name, getX() + 5, getY() + 4, Ui.TEXT);
            int x = from(), y = getY() + 4, w = room(), h = getHeight() - 8;
            for (int i = 0; i < w; i += 2) {
                float at = i / (float) w;
                int rgb = rgb(part == 0 ? at : hsv[0], part == 1 ? at : part == 0 ? 1 : hsv[1], part == 2 ? at : part == 0 ? 1 : Math.max(0.35f, hsv[2]));
                g.fill(x + i, y, Math.min(x + w, x + i + 2), y + h, 0xFF000000 | rgb);
            }
            int knob = x + Math.round(hsv[part] * (w - KNOB));
            g.fill(knob - 1, y - 2, knob + KNOB + 1, y + h + 2, 0xFF000000);
            g.fill(knob, y - 1, knob + KNOB, y + h + 1, 0xFFFFFFFF);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** Button that opens the sliders: all the hues. */
    static void rainbow(GuiGraphics g, int x, int y, int side) {
        for (int i = 0; i < side; i++) g.fill(x + i, y, x + i + 1, y + side, 0xFF000000 | rgb(i / (float) side, 0.85f, 1));
    }
}
