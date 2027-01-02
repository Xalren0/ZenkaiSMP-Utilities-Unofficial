package fr.zenkaismputilities.market;

import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Style of the ZenkaiSMP market (/ah): its colours, and its images when the modpack has them. */
public final class Market {
    private Market() {}

    public static final int GREEN = 0xFFB0D78C, RED = 0xFFE57866, TEXT = 0xFFFAF7F0, SOFT = 0xFFC9BFAE, DIM = 0xFFA99D8A;
    /** Theme colours, changed by colors(); here those of the market. HEAD and EDGE: titles of the news. */
    public static int PANEL = 0xFF12110F, CARD = 0xFF1C1914, HOVER = 0xFF282217, PICKED = 0xFF2B2418,
            LINE = 0xFF322D25, GOLD = 0xFFFC9C00, GOLD_LIGHT = 0xFFFFBC62, GOLD_DARK = 0xFF863D06, GOLD_HOVER = 0xFFFFAE2A,
            THUMB = 0xFFB0700C, HEAD = 0xFF1C1823, EDGE = 0xFFB4500F;

    public static void colors(Theme.Look look) {
        boolean own = look == Theme.DEFAULT;
        int ink = look.ink(), main = look.main();
        PANEL = own ? 0xFF12110F : ink;
        CARD = own ? 0xFF1C1914 : Theme.mix(ink, main, 0.10);
        HOVER = own ? 0xFF282217 : Theme.mix(ink, main, 0.22);
        PICKED = own ? 0xFF2B2418 : Theme.mix(ink, main, 0.30);
        LINE = own ? 0xFF322D25 : Theme.mix(ink, main, 0.36);
        GOLD = own ? 0xFFFC9C00 : main;
        GOLD_LIGHT = own ? 0xFFFFBC62 : look.light();
        GOLD_DARK = own ? 0xFF863D06 : look.dark();
        GOLD_HOVER = own ? 0xFFFFAE2A : Theme.mix(main, look.light(), 0.3);
        THUMB = own ? 0xFFB0700C : Theme.mix(main, look.dark(), 0.4);
        HEAD = own ? 0xFF1C1823 : Theme.mix(ink, main, 0.18);
        EDGE = own ? 0xFFB4500F : Theme.mix(main, look.dark(), 0.3);
    }

    /** Room taken above and below the panel by the title and the banners. */
    public static final int ABOVE = 30, BELOW = 19;

    private static final ResourceLocation BAR = art("orbtrade/bar.png"), CLOUD_TOP = art("orbtrade/nimbus-top.png"),
            CLOUD_BOTTOM = art("orbtrade/nimbus-bottom.png"), PLATE = art("shop/title-blank.png");
    private static Boolean found;

    private static ResourceLocation art(String name) {
        return new ResourceLocation("zenkaiextra", "textures/gui/" + name);
    }

    /** The images belong to the modpack: without them, plain banners are drawn. */
    private static boolean found() {
        if (found == null) {
            found = true;
            for (ResourceLocation id : new ResourceLocation[]{BAR, CLOUD_TOP, CLOUD_BOTTOM, PLATE}) {
                if (Minecraft.getInstance().getResourceManager().getResource(id).isEmpty()) found = false;
            }
        }
        return found;
    }

    public static void frame(GuiGraphics g, int x, int y, int w, int h, String title) {
        g.renderOutline(x, y, w, h, LINE);
        if (!Theme.art()) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Theme.panel(PANEL));
        if (Theme.on()) {
            if (Theme.art()) Theme.backdrop(g, x + 1, y + 1, w - 2, h - 2);
            themeBar(g, x - 4, y - 18, w + 8, 22);
            themeBar(g, x - 4, y + h - 3, w + 8, 18);
            themeBar(g, x + (w - 130) / 2, y - 28, 130, 32);
        } else if (found()) {
            g.blit(CLOUD_TOP, x + w - 32, y - 30, 0f, 0f, 41, 21, 41, 21);
            bar(g, x - 4, y - 18, w + 8, 22);
            bar(g, x - 4, y + h - 3, w + 8, 18);
            g.blit(CLOUD_BOTTOM, x - 12, y + h - 2, 0f, 0f, 41, 21, 41, 21);
            g.blit(PLATE, x + (w - 130) / 2, y - 30, 0f, 0f, 130, 34, 130, 34);
        } else {
            plainBar(g, x - 4, y - 18, w + 8, 22);
            plainBar(g, x - 4, y + h - 3, w + 8, 16);
        }
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y - 18, 0);
        g.pose().scale(1.5f, 1.5f, 1f);
        Component name = Ui.text(title.toUpperCase(Locale.ROOT)).withStyle(ChatFormatting.BOLD);
        int width = Ui.font().width(name);
        line(g, name.getVisualOrderText(), width, 0, -3, 74, GOLD_DARK, false);
        line(g, name.getVisualOrderText(), width, 0, -4, 74, TEXT, false);
        g.pose().popPose();
    }

    /** Banner stretched in the middle, edges intact. */
    private static void bar(GuiGraphics g, int x, int y, int w, int h) {
        g.blit(BAR, x, y, 6, h, 0f, 0f, 6, 23, 267, 23);
        g.blit(BAR, x + 6, y, w - 12, h, 6f, 0f, 255, 23, 267, 23);
        g.blit(BAR, x + w - 6, y, 6, h, 261f, 0f, 6, 23, 267, 23);
    }

    /** The striped banner of the server, in the theme colours. */
    private static void themeBar(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000 | PANEL);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000 | PANEL);
        Ui.across(g, x + 1, y + 1, x + w - 1, y + h - 4);
        for (int line = y + 5; line < y + h - 5; line += 6) g.fill(x + 1, line, x + w - 1, line + 2, 0x30000000);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, GOLD_LIGHT);
        g.fill(x + 1, y + h - 4, x + w - 1, y + h - 1, GOLD_DARK);
    }

    private static void plainBar(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y + h - 3, x + w - 1, y + h, GOLD_DARK);
        g.fill(x, y, x + w, y + h - 3, GOLD);
        g.fill(x + 1, y, x + w - 1, y + 1, GOLD_LIGHT);
    }

    public static void box(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        g.renderOutline(x, y, w, h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill == CARD ? Theme.panel(fill) : fill);
    }

    /** Centred text, shrunk when it sticks out. Plain shadow, as on the market: the Ui outline makes the letters heavy there. */
    public static void center(GuiGraphics g, String text, int cx, int y, int room, int color) {
        Ui.Line line = Ui.line(text);
        line(g, line.text(), line.width(), cx, y, room, color, true);
    }

    public static void draw(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(Ui.font(), Ui.line(text).text(), x, y, color, true);
    }

    private static void line(GuiGraphics g, FormattedCharSequence text, int width, int cx, int y, int room, int color, boolean shadow) {
        float scale = Math.min(1f, room / (float) Math.max(1, width));
        g.pose().pushPose();
        g.pose().translate(cx, y + 4, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(Ui.font(), text, -width / 2, -4, color, shadow);
        g.pose().popPose();
    }

    /** Label on the left, value on the right, shrunk when they do not fit. */
    public static void pair(GuiGraphics g, String label, String value, int x, int y, int w, int color) {
        int labelW = Ui.width(label), room = w - labelW - 6, valueW = Ui.width(value);
        draw(g, label, x, y, DIM);
        center(g, value, x + w - Math.min(valueW, room) / 2, y, room, color);
    }

    public enum Look { PLAIN, GOLD, RED }

    /** Market button. The text is read again on every frame: it follows the quantities without rebuilding everything. */
    public static final class Button extends AbstractButton {
        private final Supplier<String> label;
        private final Runnable action;
        private Look look = Look.PLAIN;
        private boolean check, cross;
        private ItemStack icon = ItemStack.EMPTY;
        private BooleanSupplier lit = () -> false, usable = () -> true;

        public Button(int x, int y, int w, int h, Supplier<String> label, Runnable action) {
            super(x, y, w, h, Ui.text(label.get()));
            this.label = label;
            this.action = action;
        }

        public Button look(Look look) {
            this.look = look;
            return this;
        }

        /** Checkbox in front of the text, full when the choice is active. */
        public Button check() {
            check = true;
            return this;
        }

        /** Small item in front of the text. */
        public Button icon(String id) {
            icon = Ui.icon(id);
            return this;
        }

        /** Closing cross in place of the text. */
        public Button cross() {
            cross = true;
            return this;
        }

        /** Current choice, shown in orange. */
        public Button lit(BooleanSupplier lit) {
            this.lit = lit;
            return this;
        }

        public Button usable(BooleanSupplier usable) {
            this.usable = usable;
            this.active = usable.getAsBoolean();
            return this;
        }

        public Button tip(String text) {
            setTooltip(Tooltip.create(Ui.text(text)));
            return this;
        }

        @Override
        public void onPress() {
            // The state may have changed since the last frame.
            if (usable.getAsBoolean()) action.run();
        }

        @Override
        public void playDownSound(SoundManager manager) {
            Sfx.click();
        }

        @Override
        public void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            active = usable.getAsBoolean();
            boolean hover = active && isHoveredOrFocused(), on = lit.getAsBoolean();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            if (active && (on || look != Look.PLAIN)) {
                int fill = look == Look.RED ? 0xFFB8402E : GOLD;
                box(g, x, y, w, h, hover ? (look == Look.RED ? 0xFFD05340 : GOLD_HOVER) : fill,
                        look == Look.RED ? 0xFF6A1C10 : GOLD_DARK);
                g.fill(x + 1, y + 1, x + w - 1, y + 2, look == Look.RED ? RED : GOLD_LIGHT);
            } else {
                box(g, x, y, w, h, hover ? HOVER : CARD, hover ? GOLD : LINE);
            }
            int color = !active ? 0xFF6E6658 : hover || on || look != Look.PLAIN ? TEXT : SOFT;
            if (cross) {
                for (int i = 0; i < 8; i++) {
                    int px = x + w / 2 - 4 + i, py = y + h / 2 - 4;
                    g.fill(px, py + i, px + 1, py + i + 1, color);
                    g.fill(px, py + 7 - i, px + 1, py + 8 - i, color);
                }
                return;
            }
            int left = check ? 10 : icon.isEmpty() ? 0 : 14;
            if (!icon.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x + 3, y + h / 2f - 6, 0);
                g.pose().scale(0.75f, 0.75f, 1f);
                g.renderItem(icon, 0, 0);
                g.pose().popPose();
            }
            if (check) {
                g.renderOutline(x + 5, y + h / 2 - 3, 6, 6, color);
                if (on) g.fill(x + 7, y + h / 2 - 1, x + 9, y + h / 2 + 1, color);
            }
            center(g, label.get(), x + (w + left) / 2, y + (h - 8) / 2, w - 6 - left, color);
        }
    }

    /** Input field without a border: its background is drawn by field(). */
    public static EditBox input(int x, int y, int w, String name, String hint, int max) {
        EditBox box = Ui.input(x + 5, y + 4, w - 10, 10, name, max);
        box.setBordered(false);
        box.setTextColor(TEXT);
        box.setHint(Ui.text(hint).withStyle(ChatFormatting.GRAY));
        return box;
    }

    public static void field(GuiGraphics g, EditBox box) {
        box(g, box.getX() - 5, box.getY() - 4, box.getWidth() + 10, 16, CARD, box.isFocused() ? GOLD : LINE);
    }
}
