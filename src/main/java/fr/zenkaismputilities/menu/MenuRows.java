package fr.zenkaismputilities.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.ui.Motion;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * What the menu is made of: the balls, the cards of the home page, the rows of functions. They draw themselves and say they were
 * clicked.
 */
final class MenuRows {
    private MenuRows() {}

    static final int PILL = 26, PLUS = 13;
    private static final ResourceLocation HALO = new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/gui/halo.png");
    private static final ResourceLocation[] BALLS = new ResourceLocation[MenuMap.BALLS + 1];

    static {
        for (int i = 1; i < BALLS.length; i++) BALLS[i] = new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/gui/ball" + i + ".png");
    }

    /** A Dragon Ball around its centre, turned by an angle in degrees. */
    static void ball(GuiGraphics g, int stars, double cx, double cy, double size, double angle) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        if (angle != 0) g.pose().mulPose(Axis.ZP.rotationDegrees((float) angle));
        g.pose().scale((float) (size / 32), (float) (size / 32), 1f);
        g.blit(BALLS[stars], -16, -16, 0f, 0f, 32, 32, 32, 32);
        g.pose().popPose();
    }

    /** Golden light that breathes behind a ball. */
    static void halo(GuiGraphics g, double cx, double cy, double size) {
        if (!Motion.full()) return;
        double beat = 0.5 + 0.5 * Math.sin(Motion.now() / 1100 * Math.PI * 2);
        int side = (int) (size * (1.55 + beat * 0.15)), color = Ui.GLOW;
        RenderSystem.enableBlend();
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (float) (0.25 + beat * 0.3));
        g.blit(HALO, (int) Math.round(cx - side / 2.0), (int) Math.round(cy - side / 2.0), side, side, 0f, 0f, 32, 32, 32, 32);
        g.setColor(1f, 1f, 1f, 1f);
    }

    abstract static class Press extends AbstractButton {
        Press(int x, int y, int w, int h, String name) {
            super(x, y, w, h, Ui.text(name));
        }

        @Override
        public void playDownSound(SoundManager manager) {
            Sfx.click();
        }

        @Override
        public void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** A category on the home page. Its ball is drawn afterwards, by the screen: it flies above the cards. */
    static final class Card extends Press {
        final int ball;
        /** Its ball has arrived: its light shows. */
        boolean landed;
        private final int rank;
        private final String name, count;
        private final List<FormattedCharSequence> phrase;
        private final String icon;
        private final Runnable open;
        private final boolean narrow;
        private double lift, hoveredAt = Motion.LONG_AGO;
        private boolean was;
        /** When the home page appeared. */
        double since;

        Card(int x, int y, int w, int h, int ball, int rank, MenuMap.Ball about, int functions, boolean narrow, Runnable open) {
            super(x, y, w, h, about.name());
            this.ball = ball;
            this.rank = rank;
            this.name = about.name();
            this.count = L.t("%s features").formatted(functions);
            this.phrase = Ui.split(about.phrase(), w - 12);
            this.icon = MenuMap.icon(ball);
            this.narrow = narrow;
            this.open = open;
            setTooltip(Tooltip.create(Ui.text(L.t("Drag it to move it. Key: %s").formatted(ball))));
            setTooltipDelay(1200);
        }

        @Override
        public void onPress() {
            open.run();
        }

        double size() {
            return narrow ? 24 : 32;
        }

        double ballX() {
            return getX() + (narrow ? width / 2.0 : 24);
        }

        double ballY() {
            return getY() + (narrow ? 20 : 24) - lift;
        }

        /** The ball rocks once when the mouse arrives. */
        double wobble() {
            double k = Motion.at(hoveredAt, 0, 450);
            return k >= 1 ? 0 : Math.sin(k * Math.PI * 3) * 14 * (1 - k);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hover = isHoveredOrFocused();
            if (hover && !was) hoveredAt = Motion.now();
            was = hover;
            lift = Motion.full() ? lift + ((hover ? 3 : 0) - lift) * Math.min(1, Motion.delta() * 25) : 0;
            double k = Motion.at(since, rank * 30, 220);
            if (k <= 0) return;
            g.pose().pushPose();
            if (k < 1) {
                float scale = (float) (0.6 + 0.4 * Motion.back(k));
                g.pose().translate(getX() + width / 2f, getY() + height / 2f, 0);
                g.pose().scale(scale, scale, 1f);
                g.pose().translate(-getX() - width / 2f, -getY() - height / 2f, 0);
            }
            g.pose().translate(0, -lift, 0);
            int x = getX(), y = getY();
            Ui.card(g, x, y, width, height, hover);
            if (landed) halo(g, ballX(), ballY() + lift, size());
            if (narrow) {
                Ui.center(g, name, x + width / 2, y + 40, width - 8, Ui.TEXT);
                Ui.center(g, count, x + width / 2, y + 54, width - 8, Ui.VALUE);
            } else {
                Ui.fit(g, name, x + 45, y + 13, width - 50, Ui.TEXT);
                Ui.fit(g, count, x + 45, y + 27, width - 50, Ui.VALUE);
                for (int i = 0; i < phrase.size() && 58 + i * 10 <= height; i++) Ui.draw(g, phrase.get(i), x + 6, y + 48 + i * 10, Ui.SOFT);
            }
            if (height >= 80) Ui.drawIcon(g, icon, x + width - 21, y + height - 20);
            g.pose().popPose();
        }
    }

    /** The eighth card: its title opens the whole list. */
    static final class Stars extends Press {
        private final Runnable open;
        private final int body;
        double since;

        Stars(int x, int y, int w, int h, Runnable open) {
            super(x, y, w, 22, L.t("My favorites"));
            this.body = h;
            this.open = open;
        }

        @Override
        public void onPress() {
            open.run();
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (Motion.at(since, 210, 1) <= 0) return;
            int x = getX(), y = getY();
            Ui.card(g, x, y, width, body, false);
            if (isHoveredOrFocused()) g.fill(x + 1, y + 1, x + width - 1, y + 21, Ui.HOVER);
            Ui.star(g, x + 7, y + 7, Ui.SECTION);
            Ui.fit(g, getMessage().getString(), x + 18, y + 7, width - 24, isHoveredOrFocused() ? Ui.TEXT : Ui.SECTION);
        }
    }

    /** A favourite on the home page: its name, then its switch or its value. */
    static final class Quick extends Press {
        private final ConfigRows.Entry entry;
        private final Runnable open;
        double since;

        Quick(int x, int y, int w, ConfigRows.Entry entry, Runnable open) {
            super(x, y, w, 16, entry.label());
            this.entry = entry;
            this.open = open;
            if (!entry.tip().isEmpty()) setTooltip(Tooltip.create(Ui.text(entry.tip())));
            setTooltipDelay(Ui.TIP_DELAY);
        }

        @Override
        public void onPress() {
            if (entry.on() != null) Ui.Toggle.flipped(entry.label(), getX() + width - 14, getY() + 8, !entry.on());
            (entry.act() == null ? open : entry.act()).run();
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (Motion.at(since, 210, 1) <= 0) return;
            int x = getX(), y = getY(), right = side(g, entry, x + width - 1, y + 8, width / 2);
            if (isHoveredOrFocused()) g.fill(x, y, x + 1, y + 16, Ui.ORANGE_LIGHT);
            Ui.fitTwo(g, MenuMap.brief(entry), x + 3, y + 4, right - x - 6, isHoveredOrFocused() ? Ui.TEXT : Ui.LABEL);
        }
    }

    /** Switch or value of a setting, against the right edge. Returns where the room for the name ends. */
    private static int side(GuiGraphics g, ConfigRows.Entry entry, int right, int middle, int room) {
        if (entry.on() != null) {
            Ui.Toggle.pill(g, right - PILL, middle - 5, entry.on(), entry.label());
            return right - PILL - 3;
        }
        if (entry.value().isEmpty()) return right;
        int wide = Math.min(room, Ui.width(entry.value()));
        Ui.fit(g, entry.value(), right - wide, middle - 4, wide, Ui.VALUE);
        return right - wide - 4;
    }

    /** A function in its category. The switch turns it on or off; the rest of the row opens its settings. */
    static final class Fn extends Press {
        final MenuMap.Fn fn;
        private final ConfigRows.Entry main;
        /** "3/4": how many are on, when several settings are equal. */
        private final String count;
        private final boolean sheet;
        private final Runnable open;
        private final ItemStack icon;
        private double clickX = -1;

        Fn(int x, int y, int w, int h, MenuMap.Fn fn, List<ConfigRows.Entry> settings, Runnable open) {
            super(x, y, w, h, fn.name());
            this.fn = fn;
            this.main = fn.main() ? settings.get(0) : null;
            this.sheet = settings.size() > 1 || settings.get(0).act() == null;
            this.open = open;
            this.icon = fn.icon().endsWith(".png") ? null : Ui.icon(fn.icon());
            long on = settings.stream().filter(entry -> Boolean.TRUE.equals(entry.on())).count();
            long switches = settings.stream().filter(entry -> entry.on() != null).count();
            this.count = main == null && switches > 0 ? on + "/" + switches : "";
            // The phrase is already on the row: the help only says more.
            String tip = main != null && !main.tip().isEmpty() ? main.tip() : settings.size() == 1 ? settings.get(0).tip()
                    : Ui.cut(fn.phrase(), w - 60) ? fn.phrase() : "";
            if (!tip.isEmpty()) setTooltip(Tooltip.create(Ui.text(tip)));
            setTooltipDelay(700);
        }

        private int right() {
            return getX() + width - 6 - (sheet ? PLUS + 4 : 0);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            clickX = mouseX;
            onPress();
            clickX = -1;
        }

        @Override
        public void onPress() {
            boolean toggle = main != null && main.on() != null && (!sheet || clickX >= right() - PILL && clickX < right());
            if (toggle) Ui.Toggle.flipped(main.label(), right() - PILL / 2, getY() + height / 2, !main.on());
            (toggle || !sheet ? act() : open).run();
        }

        private Runnable act() {
            return main == null ? open : main.act();
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY(), middle = y + height / 2;
            boolean hover = isHoveredOrFocused(), thin = height < 27;
            Ui.card(g, x, y, width, height, hover);
            if (icon == null) Ui.drawIcon(g, fn.icon(), x + 6, middle - 8);
            else g.renderItem(icon, x + 6, middle - 8);
            if (sheet) {
                int left = x + width - 6 - PLUS;
                boolean over = hover && mouseX >= left;
                g.fill(left, middle - 7, left + PLUS, middle + 6, over ? Ui.ORANGE_LIGHT : Ui.EDGE);
                g.fill(left + 1, middle - 6, left + PLUS - 1, middle + 5, Ui.INNER);
                g.fill(left + 4, middle - 1, left + 9, middle, Ui.ORANGE_LIGHT);
                g.fill(left + 6, middle - 3, left + 7, middle + 2, Ui.ORANGE_LIGHT);
            }
            int end = right();
            if (main != null) end = side(g, main, end, middle, width / 3);
            else if (!count.isEmpty()) {
                end -= Ui.width(count);
                Ui.draw(g, count, end, middle - 4, Ui.VALUE);
                end -= 4;
            }
            int start = x + 28, room = end - start - 2;
            Ui.fit(g, fn.name(), start, thin ? middle - 4 : middle - 10, room, Ui.TEXT);
            if (!thin) Ui.fit(g, fn.phrase(), start, middle + 2, room, Ui.SOFT);
        }
    }

    /** Small ball at the bottom, to go to another category. */
    static final class Mini extends Press {
        final int ball;
        private final Runnable open;

        Mini(int x, int y, int size, int ball, String name, Runnable open) {
            super(x, y, size, size, name);
            this.ball = ball;
            this.open = open;
            setTooltip(Tooltip.create(Ui.text(name)));
        }

        @Override
        public void onPress() {
            open.run();
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            ball(g, ball, getX() + width / 2.0, getY() + height / 2.0, isHoveredOrFocused() ? width + 3 : width, 0);
        }
    }

    /** Title of a function in a list; a click opens it. */
    static final class Title extends Press {
        private final String text;
        private final Runnable open;

        Title(int x, int y, int w, String text, Runnable open) {
            super(x, y, w, 16, text);
            this.text = text;
            this.open = open;
        }

        @Override
        public void onPress() {
            open.run();
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Ui.section(g, text, getX(), getY(), width);
            if (isHoveredOrFocused()) g.fill(getX() + 1, getY() + 15, getX() + 1 + Ui.width(text), getY() + 16, Ui.SECTION);
        }
    }
}
