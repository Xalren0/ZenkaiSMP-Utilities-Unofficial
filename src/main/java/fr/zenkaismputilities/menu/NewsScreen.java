package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/** The news, shown once after an update. Same presentation as the UPDATE panel of the server. */
public final class NewsScreen extends ZScreen {
    private static final int BAND = 15, ROW = 12, GAP = 9, STEP = 36;
    private static final int GRAY = 0xFFAAAAAA, WHITE = 0xFFFFFFFF, DARK = 0xFF5C5A5E, PINK = 0xFFFF55FF, YELLOW = 0xFFFFFF55,
            RULE = 0xFF3A3642;

    /** A row ready to draw; band: section title, on its banner. */
    private record Row(FormattedCharSequence text, int y, boolean band) {}

    /** Screen to open again on leaving, or null to go back to the game. */
    private final Screen parent;
    private final String upTo;
    /** Coming from 2.4: a list written for that player, by topic, instead of five versions in a row. */
    private final boolean curse;
    private final List<Features.Feature> shown;
    private final List<Row> rows = new ArrayList<>();
    private Component title, hint;
    private int left, top, w, h, listTop, room, content, scroll;
    private boolean dragging;

    /** All the versions, from the mod menu. */
    public NewsScreen(Screen parent, String upTo) {
        this(parent, upTo, "0");
    }

    /** Only what arrived after version "seen". */
    public NewsScreen(Screen parent, String upTo, String seen) {
        super(L.t("What's new"));
        this.parent = parent;
        this.upTo = upTo;
        curse = NewsLogic.fromCurse(seen);
        shown = Features.history(upTo);
        shown.removeIf(f -> !NewsLogic.isNew(f.since(), seen, upTo));
    }

    /** Theme colours: the orange and yellow of the server, or the player's own. */
    private static int color(char mark) {
        return switch (mark) {
            case '*' -> WHITE;
            case '_' -> Theme.on() ? Market.GOLD_LIGHT : YELLOW;
            case '^' -> Market.GOLD;
            case '~' -> PINK;
            case '(' -> DARK;
            default -> GRAY;
        };
    }

    private static MutableComponent colored(String text) {
        MutableComponent all = Ui.text("");
        for (NewsLogic.Piece piece : NewsLogic.pieces(text)) all.append(paint(piece.text(), color(piece.mark())));
        return all;
    }

    private static MutableComponent paint(String text, int color) {
        return Ui.text(text).withStyle(style -> style.withColor(color & 0xFFFFFF));
    }

    @Override
    protected void init() {
        w = Math.min(430, width - 36);
        h = Math.min(330, height - Market.ABOVE - Market.BELOW - 2);
        left = (width - w) / 2;
        top = Market.ABOVE + Math.max(0, (height - Market.ABOVE - Market.BELOW - h) / 2);
        listTop = top + 38;
        room = h - 38 - 44;
        title = paint("%s %s".formatted(Ui.BRAND, upTo), Market.GOLD);
        hint = colored(L.t("Type _/zmputils_ to open the menu. To read this again: *Menu > Settings > News and help*."));

        rows.clear();
        int y = 0;
        for (NewsNotes.Section section : (curse ? NewsNotes.sinceCurse() : NewsNotes.of(shown))) {
            if (y > 0) y += GAP;
            rows.add(new Row(paint(section.title(), color(y == 0 ? '^' : '_')).getVisualOrderText(), y, true));
            y += BAND + 5;
            for (String line : section.lines()) {
                for (FormattedCharSequence part : font.split(colored(line), w - 46)) {
                    rows.add(new Row(part, y, false));
                    y += ROW;
                }
                y += 2;
            }
        }
        content = y;

        addRenderableWidget(new Market.Button(width / 2 - 64, top + h - 25, 128, 18, () -> L.t("Close"),
                this::onClose).look(Market.Look.GOLD));
        scrollTo(scroll);
    }

    private void scrollTo(int wanted) {
        scroll = Math.max(0, Math.min(content - room, wanted));
    }

    /**
     * Only when the player closes the screen themselves: if a server change or another menu replaces it, it will be shown again. Opened
     * from the mod menu (parent), it does not count.
     */
    @Override
    public void onClose() {
        if (parent == null) Features.markSeen();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTo(scroll - (int) Math.round(scrollY * STEP));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && content > room && mouseY >= listTop && mouseY < listTop + room && mouseX >= left + w - 22
                && mouseX < left + w - 8) {
            dragging = true;
            drag(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!dragging) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        drag(mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private int thumb() {
        return Math.max(14, room * room / Math.max(1, content));
    }

    private void drag(double mouseY) {
        scrollTo((int) Math.round((mouseY - listTop - thumb() / 2.0) * (content - room) / Math.max(1, room - thumb())));
    }

    /** Centred coloured text, shrunk when it sticks out. */
    private void center(GuiGraphics g, Component text, int y, float size) {
        int wide = font.width(text);
        float scale = Math.min(size, (w - 30) / (float) Math.max(1, wide));
        g.pose().pushPose();
        g.pose().translate(width / 2f, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, -wide / 2, -4, WHITE, false);
        g.pose().popPose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, Theme.veil(0xB4000000));
        Market.frame(g, left, top, w, h, L.t("Update"));
        center(g, title, top + 20, 2f);
        int rule = Theme.on() ? Market.LINE : RULE;
        g.fill(left + 14, listTop - 6, left + w - 14, listTop - 5, rule);
        g.fill(left + 14, listTop + room + 3, left + w - 14, listTop + room + 4, rule);
        center(g, hint, listTop + room + 12, 1f);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int bottom = listTop + room, right = left + w - 24;
        g.enableScissor(left + 14, listTop, right, bottom);
        for (Row row : rows) {
            int y = listTop + row.y() - scroll;
            if (y >= bottom || y + BAND <= listTop) continue;
            if (row.band()) {
                g.fill(left + 14, y, right, y + BAND - 1, Market.HEAD);
                g.fill(left + 14, y + BAND - 1, right, y + BAND, Market.EDGE);
            }
            g.drawString(font, row.text(), left + 15, y + (row.band() ? 3 : 0), WHITE, false);
        }
        g.disableScissor();
        if (content <= room) return;
        int x = left + w - 19, y = listTop + (room - thumb()) * scroll / (content - room);
        g.fill(x, listTop, x + 5, bottom, Market.HEAD);
        g.fill(x, y, x + 5, y + thumb(), dragging ? Market.GOLD : Market.EDGE);
        g.fill(x, y, x + 5, y + 2, Market.GOLD);
    }
}
