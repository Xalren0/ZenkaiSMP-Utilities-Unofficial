package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;

/** Card of photo mode with a picture: a tab, an emote, an effect. Its name is beside the picture when there is room, else on hover. */
class PhotoCell extends AbstractButton {
    /** Room taken by the picture. */
    private static final int PICTURE = 22;

    private final Runnable action;
    private final String name;
    private String item;
    private ResourceLocation image;
    private boolean lit;

    PhotoCell(int x, int y, int w, int h, String name, Runnable action) {
        super(x, y, w, h, Ui.text(name));
        this.name = name;
        this.action = action;
        if (w < PICTURE * 2) {
            setTooltipDelay(Ui.TIP_DELAY / 2);
            setTooltip(Tooltip.create(Ui.text(name)));
        }
    }

    PhotoCell item(String id) {
        item = id;
        return this;
    }

    /** First picture of a particle, 32 pixels wide. */
    PhotoCell image(ResourceLocation from) {
        image = from;
        return this;
    }

    PhotoCell lit(boolean on) {
        lit = on;
        return this;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    public void playDownSound(SoundManager manager) {
        Sfx.click();
    }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        Ui.card(g, x, y, w, h, lit || isHovered());
        if (lit) g.fill(x, y + h - 2, x + w, y + h, Ui.ORANGE);
        boolean wide = w >= PICTURE * 2;
        int size = Math.min(16, h - 2), px = wide ? x + 11 - size / 2 : x + (w - 16) / 2, py = y + (h - size) / 2;
        if (image != null) g.blit(image, px, py, size, size, 0f, 0f, 32, 32, 32, 32);
        else Ui.drawIcon(g, item, px, py);
        if (wide) Ui.fit(g, name, x + PICTURE, y + (h - 8) / 2, w - PICTURE - 3, lit ? Ui.ORANGE_LIGHT : Ui.TEXT);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    /** The round button that takes the picture. */
    static final class Shutter extends PhotoCell {
        static final int SIZE = 32;

        Shutter(int centerX, int y, String name, Runnable action) {
            super(centerX - SIZE / 2, y, SIZE, SIZE, name, action);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX() + SIZE / 2, y = getY() + SIZE / 2;
            disc(g, x, y, 16, 0xFF000000);
            disc(g, x, y, 15, isHovered() ? Ui.ORANGE_LIGHT : Ui.ORANGE);
            disc(g, x, y, 12, 0xFF000000);
            disc(g, x, y, isHovered() ? 9 : 10, 0xFFFFFFFF);
        }

        private static void disc(GuiGraphics g, int x, int y, int radius, int color) {
            for (int row = -radius; row < radius; row++) {
                int half = (int) Math.round(Math.sqrt(radius * radius - (row + 0.5) * (row + 0.5)));
                g.fill(x - half, y + row, x + half, y + row + 1, color);
            }
        }
    }
}
