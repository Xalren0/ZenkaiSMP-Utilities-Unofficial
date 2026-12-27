package fr.zenkaismputilities;

import fr.zenkaismputilities.mixin.ChatAccess;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Sélection du texte du chat à la souris, puis copie. Un simple clic garde son effet : liens, boutons, pseudos. */
public final class ChatSelect {
    private ChatSelect() {}

    private static final int COLOR = 0x80000000;
    private static final long COPIED_MS = 1200;

    /** Une place dans le texte. La ligne est retenue elle-même : son numéro change à chaque nouveau message. */
    private record Spot(GuiMessage.Line line, int at) {}

    private static Spot from, to;
    private static boolean pressed, moved;
    private static double startX, startY;
    private static long scrolled, copied;
    /** Petit bouton Copier, là où la souris a été relâchée. */
    private static boolean offered;
    private static int tagX, tagY, tagW;

    static void clear() {
        from = to = null;
        pressed = moved = offered = false;
    }

    private static ChatComponent chat() {
        return Minecraft.getInstance().gui.getChat();
    }

    /** Hauteur du chat ouvert, en pixels d'interface, avant déplacement par le mod. */
    static double height(ChatComponent chat) {
        return chat.getLinesPerPage() * ((ChatAccess) chat).zenkaismp$lineHeight() * chat.getScale();
    }

    private static int visible(ChatComponent chat) {
        ChatAccess access = (ChatAccess) chat;
        return Math.min(chat.getLinesPerPage(), access.zenkaismp$lines().size() - access.zenkaismp$scroll());
    }

    private static StringSplitter splitter() {
        return Ui.gameSplitter();
    }

    /** Nombre de caractères avant cette abscisse. */
    private static int charAt(FormattedCharSequence line, double x) {
        StringSplitter splitter = splitter();
        float[] end = {0};
        int[] found = {0};
        line.accept((index, style, code) -> {
            float wide = splitter.stringWidth(FormattedCharSequence.codepoint(code, style));
            if (x < end[0] + wide / 2) return false;
            end[0] += wide;
            found[0]++;
            return true;
        });
        return found[0];
    }

    private static float widthTo(FormattedCharSequence line, int chars) {
        StringSplitter splitter = splitter();
        float[] end = {0};
        int[] seen = {0};
        line.accept((index, style, code) -> {
            if (seen[0]++ >= chars) return false;
            end[0] += splitter.stringWidth(FormattedCharSequence.codepoint(code, style));
            return true;
        });
        return end[0];
    }

    /** Place la plus proche de la souris, ou null si le chat est vide. */
    private static Spot spot(double mouseX, double mouseY) {
        ChatComponent chat = chat();
        ChatAccess access = (ChatAccess) chat;
        int rows = visible(chat);
        if (rows <= 0) return null;
        int row = Math.max(0, Math.min(rows - 1, (int) Math.floor(access.zenkaismp$chatY(mouseY))));
        GuiMessage.Line line = access.zenkaismp$lines().get(row + access.zenkaismp$scroll());
        return new Spot(line, charAt(line.content(), access.zenkaismp$chatX(mouseX)));
    }

    /** Vrai si l'appui est sur une ligne du chat : on attend de voir si la souris glisse. */
    static boolean press(double mouseX, double mouseY) {
        clear();
        ChatComponent chat = chat();
        ChatAccess access = (ChatAccess) chat;
        double x = access.zenkaismp$chatX(mouseX), y = access.zenkaismp$chatY(mouseY);
        if (x < -4 || x > chat.getWidth() / chat.getScale() || y < 0 || y >= visible(chat)) return false;
        from = to = spot(mouseX, mouseY);
        startX = mouseX;
        startY = mouseY;
        return pressed = from != null;
    }

    static boolean release(Screen screen, double mouseX, double mouseY) {
        if (!pressed) return false;
        pressed = false;
        if (!moved) {
            clear();
            // Pas de glissement : le clic du jeu, retenu jusqu'ici, a lieu maintenant.
            screen.mouseClicked(startX, startY, 0);
            return true;
        }
        if (text().isEmpty()) {
            clear();
            return true;
        }
        offered = true;
        tagW = Math.max(Ui.width(tag()), Ui.width(done())) + 10;
        tagX = (int) Math.max(2, Math.min(mouseX + 6, screen.width - tagW - 2));
        tagY = (int) Math.max(2, Math.min(mouseY + 6, screen.height - 46));
        return true;
    }

    private static String tag() {
        return L.t("Copy (Ctrl+C)", "Copier (Ctrl+C)");
    }

    private static String done() {
        return L.t("Copied!", "Copié !");
    }

    static boolean copyClicked(double x, double y, int button) {
        return offered && button == 0 && x >= tagX && x < tagX + tagW && y >= tagY && y < tagY + 14 && copy();
    }

    static boolean copy() {
        String text = text();
        if (text.isEmpty()) return false;
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
        copied = System.currentTimeMillis();
        return true;
    }

    /** Pendant le glissement : suit la souris, et fait défiler si elle sort du chat. Puis le bouton Copier. */
    static void frame(GuiGraphics g, Screen screen, int mouseX, int mouseY) {
        if (pressed) {
            if (!moved && Math.abs(mouseX - startX) + Math.abs(mouseY - startY) > 3) moved = true;
            if (moved) {
                ChatComponent chat = chat();
                double y = ((ChatAccess) chat).zenkaismp$chatY(mouseY);
                long now = System.currentTimeMillis();
                if ((y < 0 || y > chat.getLinesPerPage()) && now - scrolled > 50) {
                    scrolled = now;
                    chat.scrollChat(y < 0 ? -1 : 1);
                }
                to = spot(mouseX, mouseY);
            }
        }
        if (!offered) return;
        boolean hover = mouseX >= tagX && mouseX < tagX + tagW && mouseY >= tagY && mouseY < tagY + 14;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(tagX, tagY, tagX + tagW, tagY + 14, Ui.ORANGE);
        g.fill(tagX + 1, tagY + 1, tagX + tagW - 1, tagY + 13, hover ? Ui.HOVER : Ui.ROW);
        Ui.center(g, System.currentTimeMillis() - copied < COPIED_MS ? done() : tag(), tagX + tagW / 2, tagY + 3, tagW - 6, Ui.TEXT);
        g.pose().popPose();
    }

    /** Numéros de ligne et de caractère, du début (en haut) à la fin ; null sans sélection. */
    private static int[] range(List<GuiMessage.Line> lines) {
        if (from == null || to == null || !moved) return null;
        int a = -1, b = -1;
        for (int i = 0; i < lines.size() && (a < 0 || b < 0); i++) {
            if (lines.get(i) == from.line()) a = i;
            if (lines.get(i) == to.line()) b = i;
        }
        // Trop ancienne, la ligne n'est plus gardée.
        if (a < 0 || b < 0) return null;
        boolean ordered = a > b || a == b && from.at() <= to.at();
        return ordered ? new int[]{a, from.at(), b, to.at()} : new int[]{b, to.at(), a, from.at()};
    }

    private static String text() {
        List<GuiMessage.Line> lines = ((ChatAccess) chat()).zenkaismp$lines();
        int[] range = range(lines);
        if (range == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = range[0]; i >= range[2]; i--) {
            int first = i == range[0] ? range[1] : 0, last = i == range[2] ? range[3] : Integer.MAX_VALUE;
            int[] at = {0};
            lines.get(i).content().accept((index, style, code) -> {
                if (at[0] >= first && at[0] < last) out.appendCodePoint(code);
                return ++at[0] < last;
            });
            // La suite d'un long message commence déjà par une espace.
            if (lines.get(i).endOfEntry() && i > range[2]) out.append('\n');
        }
        return Emotes.plain(out.toString());
    }

    /** Appelé par le chat du jeu à la fin de son dessin : même place, même taille que le texte. */
    public static void draw(GuiGraphics g, ChatComponent chat) {
        if (from == null || !moved) return;
        ChatAccess access = (ChatAccess) chat;
        List<GuiMessage.Line> lines = access.zenkaismp$lines();
        int[] range = range(lines);
        if (range == null) return;
        float scale = (float) chat.getScale();
        int tall = access.zenkaismp$lineHeight(), bottom = (int) Math.floor((g.guiHeight() - 40) / scale);
        int color = COLOR | Ui.ORANGE & 0xFFFFFF, rows = visible(chat);
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1f);
        g.pose().translate(4, 0, 110);
        for (int row = 0; row < rows; row++) {
            int i = row + access.zenkaismp$scroll();
            if (i > range[0] || i < range[2]) continue;
            FormattedCharSequence line = lines.get(i).content();
            int x1 = i == range[0] ? Math.round(widthTo(line, range[1])) : 0;
            int x2 = Math.round(widthTo(line, i == range[2] ? range[3] : Integer.MAX_VALUE));
            g.fill(x1, bottom - (row + 1) * tall, x2, bottom - row * tall, color);
        }
        g.pose().popPose();
    }
}
