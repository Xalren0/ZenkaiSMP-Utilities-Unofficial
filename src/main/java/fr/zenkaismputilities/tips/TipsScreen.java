package fr.zenkaismputilities.tips;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.menu.SearchLogic;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * The guide. Its first page asks what the player wants to do; each topic is a list of short cards, to tick once known. The commands
 * and the rules of the server have their own page, and the search goes through everything.
 */
public final class TipsScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, LINE = 9, GO = 40, COLUMNS = 2;
    private static final String[] CHECK = {"......#", ".....##", "#...##.", "##.##..", ".###...", "..#...."};

    /** One element of the list on the right. */
    private abstract static class Item {
        final int tall;

        Item(int tall) {
            this.tall = tall;
        }

        abstract void draw(GuiGraphics g, int cy, boolean on);

        void add(int cy) {}

        boolean click() {
            return false;
        }
    }

    /** Null: the first page. */
    private Tips.Topic topic;
    private String search = "";
    private EditBox searchBox;
    private final List<Item> items = new ArrayList<>();
    private int x, y, w, h, top, left, leftW, right, rightW, scroll, total, known;

    public TipsScreen() {
        this(null);
    }

    private TipsScreen(Tips.Topic topic) {
        super(L.t("Guide"));
        this.topic = topic;
    }

    public static TipsScreen commands() {
        return new TipsScreen(Tips.Topic.COMMANDS);
    }

    public static TipsScreen rules() {
        return new TipsScreen(Tips.Topic.RULES);
    }

    private boolean home() {
        return topic == null && search.isBlank();
    }

    @Override
    protected void init() {
        w = Math.min(430, width - 16);
        h = Math.min(260, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        top = y + HEAD + 6;
        left = x + 8;
        List<Tips.Tip> all = Tips.all();
        total = all.size();
        known = (int) all.stream().filter(tip -> read().contains(tip.id())).count();
        addSearch();
        addRenderableWidget(new Market.Button(x + w - 24, y + 3, 16, 16, () -> L.t("Close"), this::onClose).cross());
        addRenderableWidget(new Market.Button(x + w - 8 - 54, y + h - FOOT + 4, 54, 16, () -> L.t("Back"), this::back));
        items.clear();
        if (home()) tiles(all);
        else {
            topics();
            fill(all);
            scroll = Math.max(0, Math.min(scroll, last()));
            int cy = top;
            for (int i = scroll; i < items.size() && cy + items.get(i).tall <= bottom(); cy += items.get(i++).tall) items.get(i).add(cy);
        }
    }

    /** The same field is put back after each letter: the cursor does not move. */
    private void addSearch() {
        int wide = w - 16 - 20;
        if (searchBox == null) {
            searchBox = Market.input(left, y + 3, wide, L.t("Search"), L.t("Search the guide: ki, sell, warp..."), 40);
            searchBox.setResponder(text -> {
                if (text.equals(search)) return;
                search = text;
                scroll = 0;
                rebuildWidgets();
                setFocused(searchBox);
            });
        }
        searchBox.setX(left + 5);
        searchBox.setY(y + 7);
        searchBox.setWidth(wide - 10);
        addRenderableWidget(searchBox);
    }

    private static List<Tips.Topic> pages() {
        List<Tips.Topic> pages = new ArrayList<>(List.of(Tips.Topic.values()));
        if (!Rules.known()) pages.remove(Tips.Topic.RULES);
        return pages;
    }

    /** First page: one large button per wish. */
    private void tiles(List<Tips.Tip> all) {
        List<Tips.Topic> pages = pages();
        int rows = (pages.size() + COLUMNS - 1) / COLUMNS, from = top + 13, step = (bottom() + 3 - from) / rows, half = (w - 16 - 4) / COLUMNS;
        for (int i = 0; i < pages.size(); i++) {
            Tips.Topic page = pages.get(i);
            List<Tips.Tip> mine = all.stream().filter(tip -> tip.topic() == page).toList();
            int done = (int) mine.stream().filter(tip -> read().contains(tip.id())).count();
            boolean alone = i == pages.size() - 1 && i % COLUMNS == 0;
            addRenderableWidget(new Tile(left + i % COLUMNS * (half + 4), from + i / COLUMNS * step, alone ? w - 16 : half, step - 4, page,
                    done, mine.size()));
        }
    }

    private void topics() {
        List<Tips.Topic> pages = pages();
        leftW = Math.min(112, w * 28 / 100);
        right = left + leftW + 6;
        rightW = x + w - 8 - right;
        int step = Math.min(22, (bottom() - top) / pages.size()), at = 0;
        for (Tips.Topic each : pages) {
            addRenderableWidget(new Market.Button(left, top + at++ * step, leftW, step - 3, each::label, () -> show(each)).icon(each.icon)
                    .lit(() -> topic == each && search.isBlank()));
        }
    }

    private void show(Tips.Topic page) {
        topic = page;
        search = "";
        searchBox = null;
        scroll = 0;
        rebuildWidgets();
    }

    /** One step back: the first page, then the menu. */
    private void back() {
        if (home()) open(ConfigScreen.back());
        else show(null);
    }

    private void fill(List<Tips.Tip> all) {
        if (!search.isBlank()) {
            for (Tips.Tip tip : all) if (SearchLogic.score(search, tip.title(), tip.text() + ' ' + tip.command()) > 0) items.add(new Card(tip));
            for (ServerCommands.Line line : ServerCommands.all())
                if (SearchLogic.score(search, line.use(), line.text()) > 0) items.add(new Command(line));
            if (items.isEmpty()) items.add(new Words(L.t("Nothing found. Try another word."), Market.DIM));
        } else if (topic == Tips.Topic.COMMANDS) {
            String group = "";
            for (ServerCommands.Line line : ServerCommands.all()) {
                if (!line.group().equals(group)) items.add(new Words(line.group(), Market.GOLD));
                group = line.group();
                items.add(new Command(line));
            }
        } else if (topic == Tips.Topic.RULES) {
            for (String line : Rules.text()) {
                boolean title = line.startsWith("#");
                items.add(new Words(title ? line.substring(1).strip() : line, title ? Market.GOLD : line.startsWith(Rules.PENALTY) ? Market.SOFT
                        : Market.TEXT));
            }
        } else for (Tips.Tip tip : all) if (tip.topic() == topic) items.add(new Card(tip));
    }

    private static Set<String> read() {
        return Settings.get().menu.tipsRead;
    }

    private int bottom() {
        return y + h - FOOT - 3;
    }

    /** First element to show when the end of the list is reached. */
    private int last() {
        int room = bottom() - top, first = items.size();
        while (first > 0 && room >= items.get(first - 1).tall) room -= items.get(--first).tall;
        return Math.min(first, Math.max(0, items.size() - 1));
    }

    private void go(String command) {
        if (command.equals(Tips.COMMANDS)) {
            show(Tips.Topic.COMMANDS);
            return;
        }
        if (minecraft.player == null) return;
        onClose();
        // Ours open a page of the mod, the others go to the server like a command typed in the chat.
        minecraft.player.connection.sendCommand(command);
    }

    private boolean goes(Tips.Tip tip) {
        String command = tip.command();
        return command.equals(Tips.COMMANDS) || !command.isEmpty() && minecraft.player != null && ServerCommands.exists(command);
    }

    private Item at(double mx, double my) {
        if (home() || mx < right || mx >= right + rightW - 8) return null;
        int cy = top;
        for (int i = scroll; i < items.size() && cy + items.get(i).tall <= bottom(); cy += items.get(i++).tall)
            if (my >= cy && my < cy + items.get(i).tall - 3) return items.get(i);
        return null;
    }

    // ------------------------------------------------------------------ keyboard and mouse

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Escape goes back one step, like in the menu.
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && !home()) {
            show(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        Item item = at(mouseX, mouseY);
        if (button != 0 || item == null || !item.click()) return false;
        Sfx.click();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (home()) return false;
        int to = Math.max(0, Math.min(last(), scroll - (int) Math.signum(scrollY)));
        if (to != scroll) {
            scroll = to;
            rebuildWidgets();
        }
        return true;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, Theme.veil(0x78000000));
        Market.frame(g, x, y, w, h, getTitle().getString());
        Market.field(g, searchBox);
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        if (home()) Ui.fit(g, L.t("What do you want to do?"), left + 2, top, w - 20, Market.GOLD);
        else {
            Item over = at(mouseX, mouseY);
            int cy = top;
            for (int i = scroll; i < items.size() && cy + items.get(i).tall <= bottom(); cy += items.get(i++).tall)
                items.get(i).draw(g, cy, items.get(i) == over);
            Ui.scrollbar(g, right + rightW - 4, top, bottom() - top, scroll * 20, last() * 20);
        }
        boolean all = known == total;
        String text = L.t("%s of %s known. Click a tip once you know it.").formatted(known, total);
        if (search.isBlank() && topic == Tips.Topic.COMMANDS) {
            all = false;
            text = L.t("Write: the command goes into your chat, and you send it yourself.");
        } else if (search.isBlank() && topic == Tips.Topic.RULES) {
            all = false;
            text = L.t("Copied from the Discord on %s. Only the Discord counts.").formatted(Rules.date());
        }
        Ui.fit(g, text, left, y + h - FOOT + 8, w - 80, all ? Market.GREEN : Market.DIM);
    }

    private static void bar(GuiGraphics g, int bx, int by, int wide, int done, int count) {
        g.fill(bx, by, bx + wide, by + 3, Market.LINE);
        g.fill(bx, by, bx + wide * done / count, by + 3, done == count ? Market.GREEN : Market.GOLD);
    }

    /** A large button of the first page. */
    private final class Tile extends AbstractButton {
        private final Tips.Topic page;
        private final int done, count;

        Tile(int x, int y, int w, int h, Tips.Topic page, int done, int count) {
            super(x, y, w, h, Ui.text(page.wish()));
            this.page = page;
            this.done = done;
            this.count = count;
        }

        @Override
        public void onPress() {
            show(page);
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
            boolean on = isHoveredOrFocused(), full = height >= 32;
            int bx = getX(), by = getY(), room = width - 34, line = by + (full ? 7 : (height - 8) / 2);
            Market.box(g, bx, by, width, height, on ? Market.HOVER : Market.CARD, on ? Market.GOLD : Market.LINE);
            Ui.drawIcon(g, page.icon, bx + 7, by + (height - 16) / 2);
            String part = count == 0 ? "" : done + " / " + count;
            int side = Ui.width(part);
            Ui.fit(g, page.wish(), bx + 29, line, room - side - 4, on ? Market.TEXT : Market.GOLD);
            if (count > 0) Ui.draw(g, part, bx + width - 6 - side, line, done == count ? Market.GREEN : Market.DIM);
            if (full) Ui.fit(g, page.phrase(), bx + 29, by + 19, room, Market.SOFT);
            if (count > 0) bar(g, bx + 1, by + height - 4, width - 2, done, count);
        }
    }

    /** A tip: its box is ticked with a click anywhere on the card. */
    private final class Card extends Item {
        private final Tips.Tip tip;
        private final List<FormattedCharSequence> lines;
        private final boolean goes;

        Card(Tips.Tip tip) {
            super(23 + (Ui.split(tip.text(), rightW - 8 - 30).size() + (tip.by() == null ? 0 : 1)) * LINE + 5);
            this.tip = tip;
            lines = Ui.split(tip.text(), rightW - 8 - 30);
            goes = goes(tip);
        }

        @Override
        void add(int cy) {
            if (!goes) return;
            Market.Button button = new Market.Button(right + rightW - 8 - GO - 3, cy + 3, GO, 14, () -> L.t("Go"), () -> go(tip.command()));
            addRenderableWidget(tip.command().equals(Tips.COMMANDS) ? button : button.tip("/" + tip.command()));
        }

        @Override
        boolean click() {
            if (!read().remove(tip.id())) read().add(tip.id());
            known += read().contains(tip.id()) ? 1 : -1;
            return true;
        }

        @Override
        void draw(GuiGraphics g, int cy, boolean on) {
            boolean done = read().contains(tip.id());
            int cw = rightW - 8, ly = cy + 20;
            Market.box(g, right, cy, cw, tall - 3, on ? Market.HOVER : Market.CARD, done ? Market.GREEN : Market.LINE);
            Ui.drawIcon(g, tip.icon(), right + 4, cy + 3);
            g.renderOutline(right + 7, cy + 22, 10, 10, done ? Market.GREEN : on ? Market.GOLD : Market.DIM);
            if (done) Ui.sprite(g, CHECK, right + 9, cy + 24, Market.GREEN);
            Ui.fit(g, tip.title(), right + 25, cy + 7, cw - 30 - (goes ? GO + 4 : 0), done ? Market.GREEN : Market.GOLD);
            for (FormattedCharSequence line : lines) {
                Ui.draw(g, line, right + 25, ly, Market.TEXT);
                ly += LINE;
            }
            if (tip.by() != null) Ui.fit(g, L.t("Idea of %s, on Discord").formatted(tip.by()), right + 25, ly + 1, cw - 30, Market.DIM);
        }
    }

    private final class Command extends Item {
        private final ServerCommands.Line line;

        Command(ServerCommands.Line line) {
            super(27);
            this.line = line;
        }

        @Override
        void add(int cy) {
            if (minecraft.player == null) return;
            addRenderableWidget(new Market.Button(right + rightW - 8 - GO - 4, cy + 5, GO, 14, () -> line.ready() ? L.t("Open") : L.t("Write"),
                    () -> {
                        if (line.ready()) go(line.use());
                        else minecraft.setScreen(new ChatScreen(line.draft()));
                    }));
        }

        @Override
        void draw(GuiGraphics g, int cy, boolean on) {
            int cw = rightW - 8, room = cw - 14 - (minecraft.player == null ? 0 : GO + 4);
            Market.box(g, right, cy, cw, tall - 3, on ? Market.HOVER : Market.CARD, Market.LINE);
            Ui.fit(g, "/" + line.use(), right + 6, cy + 4, room, Market.GREEN);
            Ui.fit(g, line.text(), right + 6, cy + 14, room, Market.TEXT);
        }
    }

    /** A title or a paragraph. */
    private final class Words extends Item {
        private final List<FormattedCharSequence> lines;
        private final int color;

        Words(String text, int color) {
            super(Ui.split(text, rightW - 16).size() * (LINE + 1) + 4);
            lines = Ui.split(text, rightW - 16);
            this.color = color;
        }

        @Override
        void draw(GuiGraphics g, int cy, boolean on) {
            for (int i = 0; i < lines.size(); i++) Ui.draw(g, lines.get(i), right + 2, cy + 2 + i * (LINE + 1), color);
        }
    }
}
