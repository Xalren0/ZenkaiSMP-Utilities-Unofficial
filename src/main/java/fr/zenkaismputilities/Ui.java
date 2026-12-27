package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.NativeImage;
import fr.zenkaismputilities.mixin.FontAccessor;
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

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;

/** Style du menu des stats de ZenkaiSMP : fin cadre orange, fond sombre rayé, titres courts, couleurs douces. */
public final class Ui {
    private Ui() {}

    public static final int TEXT = 0xFFFFFFFF, LABEL = 0xFFE4DFD4, MUTED = 0xFFA39C90;
    /** Couleurs du thème, changées par colors() ; ici celles du mod. GLOW : halo des onglets, sans opacité. */
    public static int ORANGE = 0xFFFF9C08, ORANGE_DARK = 0xFFB35C00, ORANGE_LIGHT = 0xFFFFC04D,
            INNER = 0xFF161412, STRIPE = 0xFF1C1A17, ROW = 0xFF221F1B, VALUE = 0xFFFFE593, HOVER = 0xFF2B2620,
            /** Titres de groupe : le vert d'eau des libellés du menu des stats. */
            SECTION = 0xFF7CFDD6, LINE = 0xFF2E2A24, GLOW = 0xFFE24A,
            /** Bas des dégradés de « Mes couleurs », égal à ORANGE sinon. */
            END = 0xFFFF9C08;

    static void colors(Theme.Look look) {
        boolean own = look == Theme.DEFAULT;
        ORANGE = look.main();
        END = look.end();
        ORANGE_DARK = look.dark();
        ORANGE_LIGHT = look.light();
        INNER = look.ink();
        VALUE = look.value();
        STRIPE = own ? 0xFF1C1A17 : Theme.mix(look.ink(), look.main(), 0.06);
        ROW = own ? 0xFF221F1B : Theme.mix(look.ink(), look.main(), 0.14);
        HOVER = own ? 0xFF2B2620 : Theme.mix(look.ink(), look.main(), 0.26);
        LINE = own ? 0xFF2E2A24 : Theme.mix(look.ink(), look.main(), 0.34);
        SECTION = own ? 0xFF7CFDD6 : Theme.mix(look.light(), 0xFFFFFF, 0.15);
        GLOW = own ? 0xFFE24A : look.light() & 0xFFFFFF;
    }

    public static final ResourceLocation EMBLEM = new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/gui/emblem.png");

    private static ResourceLocation logo;
    private static int logoW, logoH;
    private static boolean searched;

    /**
     * Logo ZenkaiSMP déjà installé par le modpack s'il existe, sinon notre emblème.
     * Le nom de fichier seul compte : le dossier "dialogo" contient aussi le mot. Renvoie faux pour l'emblème.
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
            // Grande image réduite : sans lissage, ses bords seraient hachés. Le réglage d'origine est remis après.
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
    private static final String BRAND = "UTILITIES (UNOFFICIAL)";

    /** Logo du serveur avec UTILITIES (UNOFFICIAL) dessous : ce mod n'est pas le mod officiel. */
    public static void logo(GuiGraphics g, int centerX, int y, int height) {
        if (art(g, centerX, y, height - 8)) center(g, text(BRAND).withStyle(ChatFormatting.BOLD), centerX, y + height - 9, 110, UTILITIES);
    }

    /** Logo en ligne : l'image, puis UTILITIES (UNOFFICIAL) en grand et une précision dessous. */
    static void brand(GuiGraphics g, int centerX, int y, int height, int room, String detail) {
        MutableComponent name = text(BRAND).withStyle(ChatFormatting.BOLD);
        int wide = Math.min(room - height - 6, Math.max(Minecraft.getInstance().font.width(name) * 2, width(detail)));
        int x = centerX - (height + 6 + wide) / 2, middle = x + height + 6 + wide / 2;
        art(g, x + height / 2, y, height);
        g.pose().pushPose();
        g.pose().translate(middle, y + height / 2f - 6, 0);
        g.pose().scale(2f, 2f, 1f);
        center(g, name, 0, -4, wide / 2, UTILITIES);
        g.pose().popPose();
        center(g, detail, middle, y + height / 2 + 6, wide, MUTED);
    }

    public static void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y, x + w - 2, y + h + 1, 0xFF000000);
        g.fill(x, y + 2, x + w, y + h - 1, 0xFF000000);
        if (Theme.art()) {
            Theme.backdrop(g, x + 3, y + 3, w - 6, h - 5);
            Theme.border(g, x, y, w, h + 1);
            return;
        }
        fade(g, x + 3, y + 1, x + w - 3, y + h);
        fade(g, x + 1, y + 3, x + w - 1, y + h - 2);
        g.fill(x + 3, y + 1, x + w - 3, y + 2, ORANGE_LIGHT);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, ORANGE_DARK);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 2, INNER);
        for (int line = y + 9; line < y + h - 6; line += 12) g.fill(x + 3, line, x + w - 3, line + 2, STRIPE);
    }

    /** Couleur vive du thème, en dégradé de haut en bas s'il en a un. */
    private static void fade(GuiGraphics g, int x1, int y1, int x2, int y2) {
        if (END == ORANGE) g.fill(x1, y1, x2, y2, ORANGE);
        else g.fillGradient(x1, y1, x2, y2, ORANGE, END);
    }

    public static void banner(GuiGraphics g, int centerX, int y, int w, String text) {
        // Le titre prend la place de son texte, sans barrer tout le panneau.
        MutableComponent title = text(text.toUpperCase()).withStyle(ChatFormatting.BOLD);
        w = Math.min(w, Math.max(80, Minecraft.getInstance().font.width(title) + 24));
        int x = centerX - w / 2;
        g.fill(x, y - 1, x + w, y + 16, 0xFF000000);
        g.fill(x - 1, y, x + w + 1, y + 15, 0xFF000000);
        fade(g, x, y, x + w, y + 13);
        g.fill(x, y, x + w, y + 1, ORANGE_LIGHT);
        g.fill(x, y + 13, x + w, y + 15, ORANGE_DARK);
        center(g, title, centerX, y + 3, w - 8, TEXT);
    }

    /** Titre d'un groupe de réglages, suivi d'un trait fin. */
    static void section(GuiGraphics g, String title, int x, int y, int w) {
        draw(g, title, x + 1, y + 6, SECTION);
        int start = x + width(title) + 7;
        if (start < x + w) g.fill(start, y + 10, x + w, y + 11, LINE);
    }

    public static ItemStack icon(String id) {
        ResourceLocation key = id == null ? null : ResourceLocation.tryParse(id);
        return key == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(key));
    }

    /** Images d'icônes déjà cherchées ; null si le modpack ne les a pas. */
    private static final Map<String, ResourceLocation> IMAGES = new HashMap<>();

    /** Icône de 16 x 16 : un objet, ou une image du modpack si son nom finit par .png. */
    static void drawIcon(GuiGraphics g, String id, int x, int y) {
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

    /** Police des écrans DragonMineZ, déjà installée par le modpack. */
    private static final ResourceLocation SERVER_FONT = new ResourceLocation("dragonminez", "smooth");
    private static Boolean serverFont;

    private static boolean serverFont() {
        if (serverFont == null) {
            serverFont = Minecraft.getInstance().getResourceManager()
                    .getResource(new ResourceLocation("dragonminez", "font/smooth.json")).isPresent();
        }
        return serverFont;
    }

    /** Texte du mod : police du serveur si elle est là, sinon celle du jeu. */
    public static MutableComponent text(String text) {
        MutableComponent component = Component.literal(text);
        return serverFont() ? component.withStyle(style -> style.withFont(SERVER_FONT)) : component;
    }

    /** Un texte prêt à dessiner : lettres dans l'ordre et largeur. */
    record Line(FormattedCharSequence text, int width) {}

    /** Les écrans redessinent les mêmes textes à chaque image : ils ne sont préparés qu'une fois. */
    private static final Map<String, Line> LINES = new HashMap<>();
    private static final int MAX_LINES = 600;

    private record Cut(int width, List<FormattedCharSequence> lines) {}

    private static final Map<String, Cut> CUTS = new HashMap<>();

    static Line line(String text) {
        Line line = LINES.get(text);
        if (line == null) {
            // Un texte qui change sans arrêt (compteur, saisie) ne doit pas remplir la mémoire.
            if (LINES.size() >= MAX_LINES) LINES.clear();
            Component component = text(text);
            line = new Line(component.getVisualOrderText(), Minecraft.getInstance().font.width(component));
            LINES.put(text, line);
        }
        return line;
    }

    /** Police ou langue peut-être changée : les largeurs sont à refaire. */
    static void forgetLines() {
        LINES.clear();
        CUTS.clear();
    }

    private static Font font;

    /**
     * Police du jeu où la police normale est remplacée par celle du serveur. Pour ce qui ne passe pas
     * par text() : champs de saisie, noms d'objets, quantités et infobulles d'objets.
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

    /** Champ de saisie : police du serveur, nom lu par le narrateur, longueur maximale. */
    public static EditBox input(int x, int y, int w, int h, String name, int max) {
        EditBox box = new EditBox(font(), x, y, w, h, text(name));
        box.setMaxLength(max);
        return box;
    }

    public static int width(String text) {
        return line(text).width();
    }

    static int width(FormattedCharSequence text) {
        return Minecraft.getInstance().font.width(text);
    }

    /** Texte du mod coupé en lignes. */
    static List<FormattedCharSequence> split(String text, int w) {
        Cut cut = CUTS.get(text);
        if (cut == null || cut.width != w) {
            if (CUTS.size() >= MAX_LINES) CUTS.clear();
            cut = new Cut(w, Minecraft.getInstance().font.split(text(text), w));
            CUTS.put(text, cut);
        }
        return cut.lines;
    }

    /** Largeurs de la police du jeu, celle du chat. */
    static StringSplitter gameSplitter() {
        return Minecraft.getInstance().font.getSplitter();
    }

    /** Message du chat coupé à sa largeur, comme le fait le jeu. */
    static List<FormattedCharSequence> chatLines(Component message, int w) {
        return ComponentRenderUtils.wrapComponents(ChatTime.shown(message), w, Minecraft.getInstance().font);
    }

    /** Émote du serveur : ZenkaiExtra la dessine avec la police du jeu, pas avec celle des menus. */
    static void emote(GuiGraphics g, String glyph, int x, int y) {
        g.drawString(Minecraft.getInstance().font, glyph, x, y, 0xFFFFFFFF, false);
    }

    /** Contour noir comme sur les écrans du serveur ; simple ombre avec la police du jeu. */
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

    /** Centré, et réduit si le texte dépasse la largeur donnée. */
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
        g.fill(x, y, x + w, y + h, lit ? ORANGE : LINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, ROW);
    }

    /** Ligne de réglage posée sur le panneau : pas de cadre, juste un fond clair au survol. */
    private static void flatRow(GuiGraphics g, int x, int y, int w, int h, boolean lit) {
        if (lit) g.fill(x, y, x + w, y + h, HOVER);
    }

    /** Une ligne : libellé à gauche, valeur à droite. */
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

    /** 0.5 devient "50%". */
    public static String percent(double value) {
        return Math.round(value * 100) + "%";
    }

    public static String whole(double value) {
        return "" + Math.round(value);
    }

    /** Petit dessin écrit en lignes de texte : un # est un pixel. Les # voisins ne font qu'un rectangle. */
    static void sprite(GuiGraphics g, String[] rows, int x, int y, int color) {
        for (int j = 0; j < rows.length; j++) {
            for (int from = rows[j].indexOf('#'); from >= 0; ) {
                int to = from + 1;
                while (to < rows[j].length() && rows[j].charAt(to) == '#') to++;
                g.fill(x + from, y + j, x + to, y + j + 1, color);
                from = rows[j].indexOf('#', to);
            }
        }
    }

    /** Barre de défilement verticale : taille visible, position et défilement maximal, en pixels. */
    public static void scrollbar(GuiGraphics g, int x, int y, int track, int offset, int max) {
        if (max <= 0) return;
        int thumb = Math.max(8, track * track / (track + max));
        int top = y + (track - thumb) * offset / max;
        g.fill(x, y, x + 2, y + track, 0xFF333333);
        g.fill(x, top, x + 2, top + thumb, 0xFFAAAAAA);
    }

    /** Bouton qui lance une action, sans dessin. */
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

        /** Sans cadre, pour une ligne de réglage. */
        Btn flat() {
            flat = true;
            return this;
        }

        /** Choix en cours : reste entouré. */
        Btn lit(boolean lit) {
            this.lit = lit;
            return this;
        }

        /** Description affichée au survol. */
        public Btn tip(String text) {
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

    /** Petite étoile devant un réglage : pleine s'il est dans les favoris. */
    static final class Star extends ActionButton {
        private static final String[] STAR = {"...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#."};
        private final boolean on;

        Star(int x, int y, boolean on, Runnable action) {
            super(x, y, 9, 16, on ? L.t("Remove from favorites", "Retirer des favoris") : L.t("Add to favorites", "Ajouter aux favoris"), action);
            this.on = on;
            setTooltip(Tooltip.create(text(getMessage().getString())));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            sprite(g, STAR, getX() + 1, getY() + 5, isHoveredOrFocused() ? ORANGE_LIGHT : on ? ORANGE : 0xFF5A5347);
        }
    }

    /** Titre d'une sous-catégorie : une flèche, et un clic la déplie ou la referme. */
    static final class Fold extends ActionButton {
        private final String title;
        private final boolean open;

        Fold(int x, int y, int w, String title, boolean open, Runnable action) {
            super(x, y, w, 16, title, action);
            this.title = title;
            this.open = open;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            flatRow(g, x, y, getWidth(), getHeight(), isHoveredOrFocused());
            for (int i = 0; i < 4; i++) {
                if (open) g.fill(x + 2 + i, y + 6 + i, x + 9 - i, y + 7 + i, ORANGE_LIGHT);
                else g.fill(x + 3 + i, y + 4 + i, x + 4 + i, y + 11 - i, ORANGE_LIGHT);
            }
            draw(g, title, x + 13, y + 4, isHoveredOrFocused() ? TEXT : SECTION);
            int start = x + 19 + width(title);
            if (start < x + getWidth()) g.fill(start, y + 8, x + getWidth(), y + 9, LINE);
        }
    }

    /** Réglage oui/non : libellé à gauche, interrupteur à droite. */
    static final class Toggle extends ActionButton {
        private static final String[] ON = {"### #  #", "# # ## #", "# # # ##", "### #  #"},
                OFF = {"### ### ###", "# # #   #", "# # ##  ##", "### #   #"};

        private final String label;
        private final boolean on;

        Toggle(int x, int y, int w, String label, boolean on, Runnable action) {
            super(x, y, w, 16, label + " " + ConfigScreen.onOff(on), action);
            this.label = label;
            this.on = on;
        }

        /** Description affichée au survol. */
        Toggle tip(String text) {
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
            pill(g, x + w - 30, y + 3, on);
        }

        /** Le même interrupteur que dans les options du serveur : vert ON, rouge OFF. */
        private static void pill(GuiGraphics g, int x, int y, boolean on) {
            int fill = on ? 0xFF22B845 : 0xFFD23A32, top = on ? 0xFF4CDB6C : 0xFFEE625A;
            g.fill(x, y - 1, x + 25, y + 11, 0xFF000000);
            g.fill(x - 1, y, x + 26, y + 10, 0xFF000000);
            g.fill(x, y, x + 25, y + 10, fill);
            g.fill(x, y, x + 25, y + 1, top);
            int knob = on ? x + 17 : x + 1;
            g.fill(knob + 1, y + 1, knob + 6, y + 9, 0xFFFFFFFF);
            g.fill(knob, y + 2, knob + 7, y + 8, 0xFFFFFFFF);
            sprite(g, on ? ON : OFF, x + (on ? 5 : 11), y + 3, 0xFFFFFFFF);
        }
    }

    /** Grand onglet orange : grossit, se soulève et s'entoure d'énergie au survol. */
    public static final class Tab extends ActionButton {
        private static final float[] PROGRESS = new float[ConfigScreen.TABS.length];

        private final String item;
        private final boolean selected, labelled;
        private final String name;
        private final int index;
        private long last = System.nanoTime();

        public Tab(int x, int y, int size, int index, String name, String item, boolean selected,
                   boolean labelled, Runnable action) {
            super(x, y, size, size, name, action);
            this.index = index;
            this.name = name;
            this.item = item;
            this.selected = selected;
            this.labelled = labelled;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - last) / 1.0e9f);
            last = now;
            boolean hover = isHoveredOrFocused();
            PROGRESS[index] += ((hover ? 1f : 0f) - PROGRESS[index]) * Math.min(1f, dt * 14f);
            float p = PROGRESS[index];
            int size = getWidth(), half = size / 2;

            g.pose().pushPose();
            g.pose().translate(getX() + half, getY() + half - p * 4 - (selected ? 2 : 0), 0);
            g.pose().scale(1 + p * 0.22f, 1 + p * 0.22f, 1f);
            for (int ring = 3; ring >= 1; ring--) {
                int alpha = (int) (p * (90 - ring * 22)) + (selected ? 40 - ring * 10 : 0);
                if (alpha > 0) {
                    int r = half + ring * 2;
                    g.fill(-r, -r, r, r, alpha << 24 | GLOW);
                }
            }
            // Contour noir aux coins coupés, comme les boutons du menu des stats.
            g.fill(-half, -half - 1, half, half + 3, 0xFF000000);
            g.fill(-half - 1, -half, half + 1, half + 2, 0xFF000000);
            g.fill(-half, half - 2, half, half + 2, ORANGE_DARK);
            if (hover || selected) g.fill(-half, -half, half, half, ORANGE_LIGHT);
            else fade(g, -half, -half, half, half);
            if (selected) g.fill(-half + 2, -half + 2, half - 2, half - 2, INNER);
            g.pose().scale(size / 24f, size / 24f, 1f);
            drawIcon(g, item, -8, -8);
            g.pose().popPose();

            if (labelled && (selected || hover)) {
                int y = getY() + size + (hover ? 9 : 7);
                // Le nom survolé passe au premier plan quand deux noms se touchent.
                if (hover || !anyHovered()) center(g, name, getX() + half, y, hover ? TEXT : VALUE);
            } else if (!labelled && hover) {
                center(g, name, getX() + half, getY() - 11, TEXT);
            }
        }

        private static boolean anyHovered() {
            for (float value : PROGRESS) if (value > 0.5f) return true;
            return false;
        }
    }

    public static final class Slider extends AbstractSliderButton {
        private final double min, max;
        private final DoubleConsumer setter;
        private final DoubleFunction<String> text;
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

        /** Description affichée au survol. */
        public Slider tip(String text) {
            setTooltip(Tooltip.create(Ui.text(text)));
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
            int fill = (int) ((getWidth() - 2) * value);
            int bar = getY() + getHeight() - 2;
            g.fill(getX() + 1, bar, getX() + getWidth() - 1, bar + 1, LINE);
            g.fill(getX() + 1, bar, getX() + 1 + fill, bar + 1, ORANGE);
            // Petit curseur : on voit où l'attraper.
            int knob = getX() + 1 + Math.max(0, Math.min(fill - 1, getWidth() - 5));
            g.fill(knob, bar - 1, knob + 3, bar + 2, ORANGE_LIGHT);
            labels(g, label, text.apply(current()), getX(), getY() - 1, getWidth(), getHeight());
        }
    }
}
