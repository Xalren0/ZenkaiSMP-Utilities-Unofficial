package fr.zenkaismputilities.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatTime;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.mixin.FontAccessor;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** Style of the ZenkaiSMP stats menu: thin orange frame, striped dark background, short titles, soft colours. */
public final class Ui {
    private Ui() {}

    public static final int TEXT = 0xFFFFFFFF, LABEL = 0xFFE4DFD4, MUTED = 0xFFA39C90;
    /** Theme colours, changed by colors(); here those of the mod. GLOW: halo of the tabs, without opacity. */
    public static int ORANGE = 0xFFFF9C08, ORANGE_DARK = 0xFFB35C00, ORANGE_LIGHT = 0xFFFFC04D,
            INNER = 0xFF161412, STRIPE = 0xFF1C1A17, ROW = 0xFF221F1B, VALUE = 0xFFFFE593, HOVER = 0xFF2B2620,
            /** Group titles: the aqua of the labels of the stats menu. */
            SECTION = 0xFF7CFDD6, LINE = 0xFF2E2A24, EDGE = 0xFF4A4237, GLOW = 0xFFE24A,
            /** Second colour of the "My colours" gradients, equal to ORANGE otherwise. */
            END = 0xFFFF9C08,
            /** Small grey texts of the cards: brighter over the colours of a theme. */
            SOFT = MUTED;

    static void colors(Theme.Look look) {
        boolean own = look == Theme.DEFAULT;
        ORANGE = look.main();
        END = look.end();
        SOFT = own ? MUTED : 0xFFD6D0C6;
        ORANGE_DARK = look.dark();
        ORANGE_LIGHT = look.light();
        INNER = look.ink();
        VALUE = look.value();
        STRIPE = own ? 0xFF1C1A17 : Theme.mix(look.ink(), look.main(), 0.06);
        ROW = own ? 0xFF221F1B : Theme.mix(look.ink(), look.main(), 0.14);
        HOVER = own ? 0xFF2B2620 : Theme.mix(look.ink(), look.main(), 0.26);
        LINE = own ? 0xFF2E2A24 : Theme.mix(look.ink(), look.main(), 0.34);
        EDGE = own ? 0xFF4A4237 : Theme.mix(look.ink(), look.main(), 0.48);
        SECTION = own ? 0xFF7CFDD6 : Theme.mix(look.light(), 0xFFFFFF, 0.15);
        GLOW = own ? 0xFFE24A : look.light() & 0xFFFFFF;
    }

    public static final ResourceLocation EMBLEM = new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/gui/emblem.png");

    private static ResourceLocation logo;
    private static int logoW, logoH;
    private static boolean searched;

    /**
     * ZenkaiSMP logo already installed by the modpack when it exists, otherwise our emblem. Only the file name counts: the "dialogo"
     * folder also contains the word. Returns false for the emblem.
     */
    private static boolean art(GuiGraphics g, int centerX, int y, int height) {
        if (!searched) {
            searched = true;
            try {
                Map<ResourceLocation, Resource> found = Minecraft.getInstance().getResourceManager()
                        .listResources("textures", id -> !id.getNamespace().equals(ZenkaiSMPUtilities.ID)
                                && id.getPath().endsWith(".png") && id.getPath().substring(id.getPath().lastIndexOf('/')).contains("logo")
                                && id.toString().contains("zenkai"));
                for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
                    try (InputStream in = entry.getValue().open(); NativeImage image = NativeImage.read(in)) {
                        logo = entry.getKey();
                        logoW = image.getWidth();
                        logoH = image.getHeight();
                        break;
                    }
                }
            } catch (Exception e) {
                ZenkaiSMPUtilities.LOGGER.warn("ZenkaiSMP logo not found", e);
            }
        }
        if (logo != null && logoH > 0 && logoW > 0) {
            int width = Math.min(110, logoW * height / logoH);
            int shown = logoH * width / logoW;
            // Large image reduced: without smoothing, its edges would be jagged. The original setting is restored afterwards.
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(logo);
            texture.setBlurMipmap(true, false);
            g.blit(logo, centerX - width / 2, y + (height - shown) / 2, width, shown,
                    0f, 0f, logoW, logoH, logoW, logoH);
            texture.restoreLastBlurMipmap();
            return true;
        }
        g.blit(EMBLEM, centerX - height / 2, y, height, height, 0f, 0f, 64, 64, 64, 64);
        return false;
    }

    private static final int UTILITIES = 0xFF5BE4F0;
    public static final String BRAND = "UTILITIES (UNOFFICIAL)";

    /** Server logo with UTILITIES (UNOFFICIAL) below: this mod is not the official one. */
    public static void logo(GuiGraphics g, int centerX, int y, int height) {
        if (art(g, centerX, y, height - 8)) center(g, text(BRAND).withStyle(ChatFormatting.BOLD), centerX, y + height - 9, 110, UTILITIES);
    }

    /** Panel of the mod. Its border is drawn as four sides, so that the game can show through the middle. */
    public static void frame(GuiGraphics g, int x, int y, int w, int h) {
        int right = x + w, bottom = y + h;
        g.fill(x + 2, y, right - 2, y + 3, 0xFF000000);
        g.fill(x + 2, bottom - 2, right - 2, bottom + 1, 0xFF000000);
        g.fill(x, y + 2, x + 3, bottom - 1, 0xFF000000);
        g.fill(right - 3, y + 2, right, bottom - 1, 0xFF000000);
        if (Theme.art()) {
            Theme.backdrop(g, x + 3, y + 3, w - 6, h - 5);
            Theme.border(g, x, y, w, h + 1);
            return;
        }
        sides(g, x + 1, y + 1, right - 1, bottom, 2, ORANGE, END);
        if (END == ORANGE) {
            g.fill(x + 3, y + 1, x + w - 3, y + 2, ORANGE_LIGHT);
            g.fill(x + 3, y + h - 1, x + w - 3, y + h, ORANGE_DARK);
        }
        g.fill(x + 3, y + 3, right - 3, bottom - 2, Theme.panel(INNER));
        int stripe = Theme.panel(STRIPE);
        for (int line = y + 9; line < bottom - 6; line += 12) g.fill(x + 3, line, right - 3, line + 2, stripe);
    }

    /** The four sides of a slant, without its corners when they are thick. */
    private static void sides(GuiGraphics g, int x1, int y1, int x2, int y2, int size, int from, int to) {
        int cut = size > 1 ? size : 0;
        side(g, x1 + cut, y1, x2 - cut, y1 + size, x1, y1, x2, y2, from, to);
        side(g, x1 + cut, y2 - size, x2 - cut, y2, x1, y1, x2, y2, from, to);
        side(g, x1, y1 + size, x1 + size, y2 - size, x1, y1, x2, y2, from, to);
        side(g, x2 - size, y1 + size, x2, y2 - size, x1, y1, x2, y2, from, to);
    }

    /** One part of a slant that covers x1, y1, x2, y2, with the colours it has there. */
    private static void side(GuiGraphics g, int left, int top, int right, int bottom, int x1, int y1, int x2, int y2, int from, int to) {
        double w = 2.0 * (x2 - x1), h = 2.0 * (y2 - y1), a = (left - x1) / w, b = (right - x1) / w, c = (top - y1) / h, d = (bottom - y1) / h;
        corners(g, left, top, right, bottom, Theme.blend(from, to, a + c), Theme.blend(from, to, b + c), Theme.blend(from, to, b + d),
                Theme.blend(from, to, a + d));
    }

    /** Bright colour of the theme, from left to right when it has two. */
    public static void across(GuiGraphics g, int x1, int y1, int x2, int y2) {
        corners(g, x1, y1, x2, y2, ORANGE, END, END, ORANGE);
    }

    /** From one colour at the top left to the other at the bottom right. */
    public static void slant(GuiGraphics g, int x1, int y1, int x2, int y2, int from, int to) {
        int middle = Theme.blend(from, to, 0.5);
        corners(g, x1, y1, x2, y2, from, middle, to, middle);
    }

    /** Rectangle with one colour per corner, clockwise from the top left: the game only knows gradients from top to bottom. */
    private static void corners(GuiGraphics g, int x1, int y1, int x2, int y2, int a, int b, int c, int d) {
        if (a == b && b == c) {
            g.fill(x1, y1, x2, y2, a);
            return;
        }
        VertexConsumer out = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f at = g.pose().last().pose();
        out.vertex(at, x1, y1, 0).color(a).endVertex();
        out.vertex(at, x1, y2, 0).color(d).endVertex();
        out.vertex(at, x2, y2, 0).color(c).endVertex();
        out.vertex(at, x2, y1, 0).color(b).endVertex();
        g.flush();
    }

    /** Card of the menu: see-through over the scenery of a trophy, in both colours with "My colours". */
    public static void card(GuiGraphics g, int x, int y, int w, int h, boolean lit) {
        Theme.Look look = Theme.current();
        int right = x + w, bottom = y + h;
        if (Theme.art()) {
            int border = lit ? ORANGE_LIGHT : 0x73000000 | ORANGE_LIGHT & 0xFFFFFF, fill = lit ? look.cardLit() : look.card();
            g.fillGradient(x + 1, y + 1, right - 1, bottom - 1, Theme.panel(look.top() << 24 | fill),
                    Theme.panel(look.bottom() << 24 | fill));
            g.fill(x, y, right, y + 1, border);
            g.fill(x, bottom - 1, right, bottom, border);
            g.fill(x, y + 1, x + 1, bottom - 1, border);
            g.fill(right - 1, y + 1, right, bottom - 1, border);
        } else if (END != ORANGE) {
            sides(g, x, y, right, bottom, 1, lit ? ORANGE_LIGHT : ORANGE, END);
            double part = lit ? 0.5 : 0.17;
            int first = Theme.panel(Theme.mix(INNER, ORANGE, part)), last = Theme.panel(Theme.mix(INNER, END, part));
            if (lit) slant(g, x + 1, y + 1, right - 1, bottom - 1, first, last);
            else g.fillGradient(x + 1, y + 1, right - 1, bottom - 1, first, last);
        } else {
            g.renderOutline(x, y, w, h, lit ? 0xFF000000 | GLOW : EDGE);
            g.fill(x + 1, y + 1, right - 1, bottom - 1, Theme.panel(lit ? HOVER : ROW));
        }
    }

    public static void banner(GuiGraphics g, int centerX, int y, int w, String text) {
        // The title takes the place of its text, without crossing the whole panel.
        MutableComponent title = text(text.toUpperCase(Locale.ROOT)).withStyle(ChatFormatting.BOLD);
        w = Math.min(w, Math.max(80, Minecraft.getInstance().font.width(title) + 24));
        int x = centerX - w / 2;
        g.fill(x, y - 1, x + w, y + 16, 0xFF000000);
        g.fill(x - 1, y, x + w + 1, y + 15, 0xFF000000);
        across(g, x, y, x + w, END == ORANGE ? y + 13 : y + 15);
        g.fill(x, y, x + w, y + 1, ORANGE_LIGHT);
        if (END == ORANGE) g.fill(x, y + 13, x + w, y + 15, ORANGE_DARK);
        center(g, title, centerX, y + 3, w - 8, TEXT);
    }

    /** Title of a group of settings, followed by a thin line. */
    public static void section(GuiGraphics g, String title, int x, int y, int w) {
        draw(g, title, x + 1, y + 6, SECTION);
        int start = x + width(title) + 7;
        if (start < x + w) g.fill(start, y + 10, x + w, y + 11, LINE);
    }

    public static ItemStack icon(String id) {
        ResourceLocation key = id == null ? null : ResourceLocation.tryParse(id);
        return key == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(key));
    }

    /** Icon images already looked up; null when the modpack does not have them. */
    private static final Map<String, ResourceLocation> IMAGES = new HashMap<>();

    /** 16 x 16 icon: an item, or a modpack image when its name ends with .png. */
    public static void drawIcon(GuiGraphics g, String id, int x, int y) {
        if (id == null || !id.endsWith(".png")) {
            g.renderItem(icon(id), x, y);
            return;
        }
        if (!IMAGES.containsKey(id)) {
            ResourceLocation key = ResourceLocation.tryParse(id);
            IMAGES.put(id, key != null && Theme.present(key) ? key : null);
        }
        ResourceLocation image = IMAGES.get(id);
        if (image == null) g.renderItem(icon("minecraft:paper"), x, y);
        else g.blit(image, x, y, 16, 16, 0f, 0f, 16, 16, 16, 16);
    }

    /** Font of the DragonMineZ screens, already installed by the modpack. */
    private static final ResourceLocation SERVER_FONT = new ResourceLocation("dragonminez", "smooth");
    private static Boolean serverFont;

    private static boolean serverFont() {
        if (serverFont == null) {
            serverFont = Minecraft.getInstance().getResourceManager()
                    .getResource(new ResourceLocation("dragonminez", "font/smooth.json")).isPresent();
        }
        return serverFont;
    }

    /** Mod text: the server font when present, otherwise the game's. */
    public static MutableComponent text(String text) {
        MutableComponent component = Component.literal(text);
        return serverFont() ? component.withStyle(style -> style.withFont(SERVER_FONT)) : component;
    }

    /** A text ready to draw: letters in order and width. */
    public record Line(FormattedCharSequence text, int width) {}

    /** Screens draw the same texts again on every frame: they are only prepared once. */
    private static final Map<String, Line> LINES = new HashMap<>();
    private static final int MAX_LINES = 600;

    private record Cut(int width, List<FormattedCharSequence> lines) {}

    private static final Map<String, Cut> CUTS = new HashMap<>();

    public static Line line(String text) {
        Line line = LINES.get(text);
        if (line == null) {
            // A text that keeps changing (counter, input) must not fill the memory.
            if (LINES.size() >= MAX_LINES) LINES.clear();
            Component component = text(text);
            line = new Line(component.getVisualOrderText(), Minecraft.getInstance().font.width(component));
            LINES.put(text, line);
        }
        return line;
    }

    /** Font or language perhaps changed: the widths must be computed again. */
    public static void forgetLines() {
        LINES.clear();
        CUTS.clear();
    }

    private static Font font;

    /**
     * Game font where the normal font is replaced by the server's. For what does not go through text(): input fields, item names,
     * quantities and item tooltips.
     */
    public static Font font() {
        Font game = Minecraft.getInstance().font;
        if (!serverFont()) return game;
        if (font == null) {
            Function<ResourceLocation, FontSet> fonts = ((FontAccessor) game).zenkaismp$fonts();
            font = new Font(id -> fonts.apply(Style.DEFAULT_FONT.equals(id) ? SERVER_FONT : id), false);
        }
        return font;
    }

    /** Input field: server font, name read by the narrator, maximum length. */
    public static EditBox input(int x, int y, int w, int h, String name, int max) {
        EditBox box = new EditBox(font(), x, y, w, h, text(name));
        box.setMaxLength(max);
        return box;
    }

    public static int width(String text) {
        return line(text).width();
    }

    public static int width(FormattedCharSequence text) {
        return Minecraft.getInstance().font.width(text);
    }

    /** Mod text split into lines. */
    public static List<FormattedCharSequence> split(String text, int w) {
        Cut cut = CUTS.get(text);
        if (cut == null || cut.width != w) {
            if (CUTS.size() >= MAX_LINES) CUTS.clear();
            cut = new Cut(w, Minecraft.getInstance().font.split(text(text), w));
            CUTS.put(text, cut);
        }
        return cut.lines;
    }

    /** Widths of the game font, the one of the chat. */
    public static StringSplitter gameSplitter() {
        return Minecraft.getInstance().font.getSplitter();
    }

    /** Chat message split at its width, as the game does. */
    public static List<FormattedCharSequence> chatLines(Component message, int w) {
        return ComponentRenderUtils.wrapComponents(ChatTime.shown(message), w, Minecraft.getInstance().font);
    }

    /** Server emote: ZenkaiExtra draws it with the game font, not with the one of the menus. */
    public static void emote(GuiGraphics g, String glyph, int x, int y) {
        g.drawString(Minecraft.getInstance().font, glyph, x, y, 0xFFFFFFFF, false);
    }

    /** Black outline as on the server screens; plain shadow with the game font. */
    public static void draw(GuiGraphics g, FormattedCharSequence text, int x, int y, int color) {
        Font font = Minecraft.getInstance().font;
        if (serverFont()) {
            g.drawString(font, text, x + 1, y, 0xFF000000, false);
            g.drawString(font, text, x - 1, y, 0xFF000000, false);
            g.drawString(font, text, x, y + 1, 0xFF000000, false);
            g.drawString(font, text, x, y - 1, 0xFF000000, false);
            g.drawString(font, text, x, y, color, false);
        } else {
            g.drawString(font, text, x, y, color, true);
        }
    }

    public static void draw(GuiGraphics g, String text, int x, int y, int color) {
        draw(g, line(text).text(), x, y, color);
    }

    /** Centred, and shrunk when the text exceeds the given width. */
    public static void center(GuiGraphics g, Component text, int centerX, int y, int maxWidth, int color) {
        center(g, text.getVisualOrderText(), Minecraft.getInstance().font.width(text), centerX, y, maxWidth, color);
    }

    public static void center(GuiGraphics g, String text, int centerX, int y, int maxWidth, int color) {
        Line line = line(text);
        center(g, line.text(), line.width(), centerX, y, maxWidth, color);
    }

    private static void center(GuiGraphics g, FormattedCharSequence text, int width, int centerX, int y, int maxWidth, int color) {
        float scale = Math.min(1f, maxWidth / (float) Math.max(1, width));
        g.pose().pushPose();
        g.pose().translate(centerX, y + 4, 0);
        g.pose().scale(scale, scale, 1f);
        draw(g, text, -width / 2, -4, color);
        g.pose().popPose();
    }

    public static void center(GuiGraphics g, String text, int centerX, int y, int color) {
        center(g, text, centerX, y, Integer.MAX_VALUE, color);
    }

    private static void row(GuiGraphics g, int x, int y, int w, int h, boolean lit) {
        if (lit) across(g, x, y, x + w, y + h);
        else g.fill(x, y, x + w, y + h, LINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, ROW);
    }

    /** Settings row laid on the panel: no frame, just a light background on hover. */
    private static void flatRow(GuiGraphics g, int x, int y, int w, int h, boolean lit) {
        if (lit) g.fill(x, y, x + w, y + h, HOVER);
    }

    /** From the left, and shrunk when the text exceeds the given width. */
    public static void fit(GuiGraphics g, String text, int x, int y, int room, int color) {
        Line line = line(text);
        float scale = Math.min(1f, room / (float) Math.max(1, line.width()));
        boolean cut = scale < SMALLEST;
        if (cut) scale = SMALLEST;
        g.pose().pushPose();
        g.pose().translate(x, y + 4, 0);
        g.pose().scale(scale, scale, 1f);
        if (cut) {
            // Too small to read: the first words, then dots.
            FormattedCharSequence start = split(text, Math.max(20, (int) (room / SMALLEST) - 8)).get(0);
            draw(g, start, 0, -4, color);
            draw(g, "...", Minecraft.getInstance().font.width(start) + 1, -4, color);
        } else draw(g, line.text(), 0, -4, color);
        g.pose().popPose();
    }

    private static final float SMALLEST = 0.75f;

    /** The whole text does not fit in this room at a readable size. */
    public static boolean cut(String text, int room) {
        return width(text) * SMALLEST > room;
    }

    /** Like fit, on two lines when one is not enough. */
    public static void fitTwo(GuiGraphics g, String text, int x, int y, int room, int color) {
        if (!cut(text, room)) {
            fit(g, text, x, y, room, color);
            return;
        }
        List<FormattedCharSequence> lines = split(text, (int) (room / SMALLEST));
        g.pose().pushPose();
        g.pose().translate(x, y - 3, 0);
        g.pose().scale(SMALLEST, SMALLEST, 1f);
        for (int i = 0; i < 2 && i < lines.size(); i++) draw(g, lines.get(i), 0, i * 10, color);
        g.pose().popPose();
    }

    /** Time spent on a widget before its help shows, in milliseconds: moving through the menu stays clear. */
    public static final int TIP_DELAY = 350;

    private static final String[] STAR = {"...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#."};

    public static void star(GuiGraphics g, int x, int y, int color) {
        sprite(g, STAR, x, y, color);
    }

    /** A row: label on the left, value on the right. */
    public static void labels(GuiGraphics g, String label, String value, int x, int y, int w, int h) {
        int ty = y + (h - 8) / 2;
        if (value.isEmpty()) {
            center(g, label, x + w / 2, ty, w - 8, TEXT);
            return;
        }
        int room = w - 10, need = width(label) + width(value) + 6;
        float scale = Math.min(1f, room / (float) need);
        g.pose().pushPose();
        g.pose().translate(x + 5, ty + 4, 0);
        g.pose().scale(scale, scale, 1f);
        draw(g, label, 0, -4, LABEL);
        draw(g, value, (int) (room / scale) - width(value), -4, VALUE);
        g.pose().popPose();
    }

    /** 0.5 becomes "50%". */
    public static String percent(double value) {
        return Math.round(value * 100) + "%";
    }

    public static String whole(double value) {
        return "" + Math.round(value);
    }

    /** Small drawing written as lines of text: a # is a pixel. Neighbouring # make a single rectangle. */
    public static void sprite(GuiGraphics g, String[] rows, int x, int y, int color) {
        for (int j = 0; j < rows.length; j++) {
            for (int from = rows[j].indexOf('#'); from >= 0; ) {
                int to = from + 1;
                while (to < rows[j].length() && rows[j].charAt(to) == '#') to++;
                g.fill(x + from, y + j, x + to, y + j + 1, color);
                from = rows[j].indexOf('#', to);
            }
        }
    }

    /** Vertical scroll bar: visible size, position and maximum scroll, in pixels. */
    public static void scrollbar(GuiGraphics g, int x, int y, int track, int offset, int max) {
        if (max <= 0) return;
        int thumb = Math.max(8, track * track / (track + max));
        int top = y + (track - thumb) * offset / max;
        g.fill(x, y, x + 2, y + track, 0xFF333333);
        g.fill(x, top, x + 2, top + thumb, 0xFFAAAAAA);
    }

    /** Button that starts an action, without a drawing. */
    private abstract static class ActionButton extends AbstractButton {
        private final Runnable action;

        ActionButton(int x, int y, int w, int h, String name, Runnable action) {
            super(x, y, w, h, Component.literal(name));
            this.action = action;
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
        public void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    public static class Btn extends ActionButton {
        private final String label, value;
        private boolean flat, lit;

        public Btn(int x, int y, int w, String label, String value, Runnable action) {
            super(x, y, w, 16, label + " " + value, action);
            this.label = label;
            this.value = value;
        }

        /** Without a frame, for a settings row. */
        public Btn flat() {
            flat = true;
            return this;
        }

        /** Current choice: stays outlined. */
        public Btn lit(boolean lit) {
            this.lit = lit;
            return this;
        }

        /** Description shown on hover. */
        public Btn tip(String text) {
            setTooltipDelay(TIP_DELAY);
            setTooltip(Tooltip.create(Ui.text(text)));
            return this;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (flat) flatRow(g, getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused());
            else row(g, getX(), getY(), getWidth(), getHeight(), lit || isHoveredOrFocused());
            if (lit) g.fill(getX() + 1, getY() + getHeight() - 3, getX() + getWidth() - 1, getY() + getHeight() - 1, ORANGE);
            labels(g, label, value, getX(), getY(), getWidth(), getHeight());
        }
    }

    /** Small star in front of a setting: full when it is in the favourites. */
    public static final class Star extends ActionButton {
        private final boolean on;

        public Star(int x, int y, boolean on, Runnable action) {
            super(x, y, 9, 16, on ? L.t("Remove from favorites") : L.t("Add to favorites"), action);
            this.on = on;
            setTooltip(Tooltip.create(text(getMessage().getString())));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            star(g, getX() + 1, getY() + 5, isHoveredOrFocused() ? ORANGE_LIGHT : on ? ORANGE : 0xFF5A5347);
        }
    }

    /** Yes/no setting: label on the left, switch on the right. */
    public static final class Toggle extends ActionButton {
        private static final String[] ON = {"### #  #", "# # ## #", "# # # ##", "### #  #"},
                OFF = {"### ### ###", "# # #   #", "# # ##  ##", "### #   #"};

        private final String label;
        private final boolean on;

        public Toggle(int x, int y, int w, String label, boolean on, Runnable action) {
            super(x, y, w, 16, label + " " + ConfigScreen.onOff(on), () -> {
                flipped(label, x + w - 18, y + 8, !on);
                action.run();
            });
            this.label = label;
            this.on = on;
        }

        /** Description shown on hover. */
        public Toggle tip(String text) {
            setTooltipDelay(TIP_DELAY);
            setTooltip(Tooltip.create(Ui.text(text)));
            return this;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            flatRow(g, x, y, w, h, isHoveredOrFocused());
            int room = w - 42, need = Ui.width(label);
            float scale = Math.min(1f, room / (float) Math.max(1, need));
            g.pose().pushPose();
            g.pose().translate(x + 5, y + h / 2f, 0);
            g.pose().scale(scale, scale, 1f);
            draw(g, label, 0, -4, LABEL);
            g.pose().popPose();
            pill(g, x + w - 30, y + 3, on, label);
        }

        /** Switch that has just been clicked: its button slides. The row itself is made again on each click. */
        private static String moved = "";
        private static double movedAt;

        public static void flipped(String label, int x, int y, boolean on) {
            moved = label;
            movedAt = Motion.now();
            if (on) Motion.burst(x, y, 10, 22, 400);
        }

        /** The same switch as in the server options: green ON, red OFF. */
        public static void pill(GuiGraphics g, int x, int y, boolean on, String label) {
            double k = label.equals(moved) ? Motion.at(movedAt, 0, 160) : 1, to = on ? k : 1 - k;
            int fill = Motion.mix(0xD23A32, 0x22B845, to), top = Motion.mix(0xEE625A, 0x4CDB6C, to);
            g.fill(x, y - 1, x + 25, y + 11, 0xFF000000);
            g.fill(x - 1, y, x + 26, y + 10, 0xFF000000);
            g.fill(x, y, x + 25, y + 10, fill);
            g.fill(x, y, x + 25, y + 1, top);
            // One pixel too far, then back.
            double slide = Motion.back(k);
            int knob = x + 1 + (int) Math.round(16 * (on ? slide : 1 - slide));
            g.fill(knob + 1, y + 1, knob + 6, y + 9, 0xFFFFFFFF);
            g.fill(knob, y + 2, knob + 7, y + 8, 0xFFFFFFFF);
            sprite(g, on ? ON : OFF, x + (on ? 5 : 11), y + 3, 0xFFFFFFFF);
        }
    }

    public static final class Slider extends AbstractSliderButton {
        private final double min, max;
        private final DoubleConsumer setter;
        private final DoubleFunction<String> text;
        private DoubleSupplier source;
        private final String label;

        public Slider(int x, int y, int w, String label, double current, double min, double max,
                      DoubleConsumer setter, DoubleFunction<String> text) {
            super(x, y, w, 16, Component.literal(label), Math.max(0, Math.min(1, (current - min) / (max - min))));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            this.text = text;
            updateMessage();
        }

        /** Description shown on hover. */
        public Slider tip(String text) {
            setTooltipDelay(TIP_DELAY);
            setTooltip(Tooltip.create(Ui.text(text)));
            return this;
        }

        /** The value also changes by itself: read again on every frame. */
        public Slider follow(DoubleSupplier source) {
            this.source = source;
            return this;
        }

        private double current() {
            return min + value * (max - min);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(label + " " + text.apply(current())));
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            Sfx.click();
        }

        @Override
        protected void applyValue() {
            setter.accept(current());
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            flatRow(g, getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused());
            if (source != null) value = Math.max(0, Math.min(1, (source.getAsDouble() - min) / (max - min)));
            int fill = (int) ((getWidth() - 2) * value);
            int bar = getY() + getHeight() - 2;
            g.fill(getX() + 1, bar, getX() + getWidth() - 1, bar + 1, LINE);
            g.fill(getX() + 1, bar, getX() + 1 + fill, bar + 1, ORANGE);
            // Small handle: it shows where to grab it.
            int knob = getX() + 1 + Math.max(0, Math.min(fill - 1, getWidth() - 5));
            g.fill(knob, bar - 1, knob + 3, bar + 2, ORANGE_LIGHT);
            labels(g, label, text.apply(current()), getX(), getY() - 1, getWidth(), getHeight());
        }
    }
}
