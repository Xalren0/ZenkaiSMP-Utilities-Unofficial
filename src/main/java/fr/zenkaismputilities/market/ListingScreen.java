package fr.zenkaismputilities.market;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.craft.SmeltScreen;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * "Listings" page of the sale menu: which items to show in the chat when someone lists them, and from which unit price a sound warns.
 * Sorting the announcements remains the job of ListingBook.
 */
public final class ListingScreen extends ZScreen {
    static final int TAB = 74;
    private static final int HEAD = 20, FOOT = 24, CARD_H = 58, GAP = 5, SIDE = 146;
    private static final float SMALL = 0.75f;

    private static String search = "";
    private static boolean mine, keys;

    private final boolean fromMarket;
    private List<ListingBook.Entry> all = List.of(), items = List.of();
    /** Keys of the chosen items: read again after each change, never on every frame. */
    private final Set<String> chosen = new HashSet<>();
    private final Map<String, MarketSettings.PriceAlert> alerts = new HashMap<>();
    private ListingBook.Entry selected;
    private String price = "", message = "";
    private boolean good;

    private int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, countRight;
    private float scroll, target;
    private boolean dragging;
    private long last = System.nanoTime();
    private EditBox searchBox, priceBox;

    /** fromMarket: the sale menu comes from the auction house, Back returns there. */
    public ListingScreen(boolean fromMarket) {
        super(L.t("Listings"));
        this.fromMarket = fromMarket;
    }

    // ------------------------------------------------------------------ data

    private void refresh() {
        Settings s = Settings.get();
        chosen.clear();
        for (String name : s.market.listingItems) chosen.add(MarketLogic.key(name));
        String wanted = MarketLogic.key(search);
        List<ListingBook.Entry> shown = new ArrayList<>();
        Set<String> known = new HashSet<>();
        // "All names with this word", then the items, from the most to the least listed. The player's choices have their own filter.
        List<String> own = new ArrayList<>(s.market.listingItems);
        alerts.clear();
        for (MarketSettings.PriceAlert alert : s.market.priceAlerts) {
            own.add(alert.item);
            alerts.put(MarketLogic.key(alert.item), alert);
        }
        if (!mine) {
            // The "All with key" card also covers the keys the server will add later.
            if (keys && wanted.isEmpty()) add(shown, known, ListingBook.entry(MarketLogic.ANY + "key"), wanted);
            if (!keys && wanted.length() > 1 && !wanted.startsWith(MarketLogic.ANY))
                add(shown, known, ListingBook.entry(MarketLogic.ANY + wanted), wanted);
            for (ListingBook.Entry entry : all) if (!keys || entry.key().endsWith("key")) add(shown, known, entry, wanted);
            if (keys) {
                items = shown;
                target = Math.max(0, Math.min(target, maxScroll()));
                return;
            }
        }
        // At the end, a choice that is not in the list (a word, a former name): it stays visible so that it can be removed.
        for (String name : own) add(shown, known, ListingBook.entry(name), wanted);
        items = shown;
        target = Math.max(0, Math.min(target, maxScroll()));
    }

    private static void add(List<ListingBook.Entry> list, Set<String> known, ListingBook.Entry entry, String wanted) {
        if (entry.key().contains(wanted) && known.add(entry.key())) list.add(entry);
    }

    private void say(boolean good, String text) {
        this.good = good;
        message = text;
    }

    // ------------------------------------------------------------------ buttons

    private Market.Button button(int bx, int by, int bw, Supplier<String> label, Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, 16, label, () -> {
            action.run();
            refresh();
        }));
    }

    @Override
    protected void init() {
        w = Math.min(460, width - 16);
        h = Math.min(295, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        if (all.isEmpty()) all = ListingBook.all();
        priceBox = null;
        int top = y + HEAD + 4;
        gridX = x + 8;
        gridW = w - 16 - (selected == null ? 0 : SIDE + 6);
        gridY = top + 38;
        gridH = y + h - FOOT - 4 - gridY;
        columns = Math.max(1, Math.min(5, (gridW - 8 + GAP) / (80 + GAP)));
        cardW = (gridW - 8 - (columns - 1) * GAP) / columns;

        Settings s = Settings.get();
        String[] modes = {L.t("Show all"), L.t("Hide chosen"), L.t("Only chosen")};
        String[] tips = {L.t("Every listing shows in the chat."),
                L.t("The chosen items no longer show in the chat when someone lists them."),
                L.t("Only the chosen items show in the chat when someone lists them.")};
        int chip = gridW / modes.length;
        for (int i = 0; i < modes.length; i++) {
            int mode = i;
            button(gridX + i * chip, top, i == modes.length - 1 ? gridW - i * chip : chip - 2, () -> modes[mode],
                    () -> s.market.listingMode = mode)
                    .lit(() -> s.market.listingMode == mode).tip(tips[i]);
        }
        int mineW = Math.min(100, gridW / 3), keysW = Math.min(64, gridW / 4);
        searchBox = Market.input(gridX, top + 19, gridW - mineW - keysW - 8, L.t("Search"), L.t("Search by name..."), 40);
        searchBox.setValue(search);
        searchBox.setResponder(text -> {
            search = text;
            target = 0;
            refresh();
        });
        addRenderableWidget(searchBox);
        button(gridX + gridW - mineW - keysW - 4, top + 19, keysW, () -> L.t("Keys"), () -> {
            keys = !keys;
            mine = false;
            target = 0;
        }).check().lit(() -> keys).tip(L.t("Only the keys. A new key joins the list the first time someone lists it."));
        button(gridX + gridW - mineW, top + 19, mineW, () -> L.t("My choices"), () -> {
            mine = !mine;
            keys = false;
            target = 0;
        }).check().lit(() -> mine).tip(L.t("Only the items you chose, and your price alerts."));
        if (selected != null) initSide(x + w - 8 - SIDE, top);

        button(x + w - 8 - 16, y + 3, 16, () -> L.t("Close"), this::onClose).cross();
        button(x + w - 30 - 2 * (TAB + 2), y + 3, TAB, () -> L.t("Sell"),
                () -> open(new SellScreen(fromMarket))).icon("minecraft:gold_ingot");
        button(x + w - 30 - (TAB + 2), y + 3, TAB, () -> L.t("Listings"), () -> { }).icon("minecraft:bell").lit(() -> true);
        int by = y + h - FOOT + 4, soundW = Math.min(150, (w - 16) / 2);
        button(x + w - 8 - soundW, by, soundW, () -> L.t("Price alerts: %s").formatted(ConfigScreen.onOff(s.market.listingAlert)),
                () -> s.market.listingAlert = !s.market.listingAlert)
                .check().lit(() -> s.market.listingAlert).tip(L.t(
                        "A sound when an item is listed at your price or less, for one item. Pick the sound in the mod menu > My style > Themes, sounds, icons."));
        button(x + w - 8 - soundW - 58, by, 54, () -> L.t("Back"), () -> open(new SellScreen(fromMarket)));
        countRight = x + w - 8 - soundW - 64;
        refresh();
        scroll = target;
    }

    /** True when the right column has room for a large icon. */
    private boolean tall() {
        return h - HEAD - FOOT - 8 >= 166;
    }

    private void initSide(int sx, int top) {
        ListingBook.Entry entry = selected;
        Settings s = Settings.get();
        int bx = sx + 6, bw = SIDE - 12, by = top + (tall() ? 58 : 24);
        button(bx, by, bw, () -> s.market.listingMode == MarketLogic.ONLY ? L.t("Show in the chat") : L.t("Hide in the chat"),
                () -> choose(entry))
                .check().lit(() -> chosen.contains(entry.key())).tip(L.t("For the message sent when someone lists this item."));
        priceBox = Market.input(bx, by + 34, bw - 34, L.t("Price"), L.t("Price: 8M, 500k"), 24);
        priceBox.setValue(price);
        priceBox.setResponder(text -> price = text);
        addRenderableWidget(priceBox);
        button(bx + bw - 30, by + 34, 30, () -> "OK", this::alert).lit(() -> {
            MarketSettings.PriceAlert alert = alerts.get(entry.key());
            return SellLogic.parsePrice(price) != (alert == null ? -1 : alert.price);
        }).tip(L.t("Rings when one costs this price or less. For a stack, the price is divided by the quantity."));
        button(bx, by + 53, bw, () -> L.t("Remove the alert"), () -> {
            s.market.priceAlerts.remove(alerts.get(entry.key()));
            priceBox.setValue("");
            message = "";
        }).usable(() -> alerts.containsKey(entry.key()));
    }

    // ------------------------------------------------------------------ actions

    private void choose(ListingBook.Entry entry) {
        Settings s = Settings.get();
        boolean removed = s.market.listingItems.removeIf(name -> MarketLogic.key(name).equals(entry.key()));
        if (removed) return;
        if (s.market.listingItems.size() >= MarketSettings.MAX_LISTINGS) {
            full();
            return;
        }
        s.market.listingItems.add(0, entry.name());
        // Choosing an item must have an immediate effect.
        if (s.market.listingMode == MarketLogic.ALL) s.market.listingMode = MarketLogic.HIDE;
    }

    private void alert() {
        long value = SellLogic.parsePrice(price);
        if (value < 1) {
            say(false, L.t("Invalid price"));
            return;
        }
        Settings s = Settings.get();
        MarketSettings.PriceAlert alert = alerts.get(selected.key());
        if (alert == null) {
            if (s.market.priceAlerts.size() >= MarketSettings.MAX_LISTINGS) {
                full();
                return;
            }
            s.market.priceAlerts.add(0, alert = new MarketSettings.PriceAlert(selected.name(), value));
        }
        alert.price = value;
        s.market.listingAlert = true;
        priceBox.setValue(SellLogic.format(value));
        say(true, L.t("Alert at %s $ or less").formatted(SellLogic.format(value)));
        Sfx.play(Sfx.Slot.MARKET);
    }

    private void full() {
        say(false, L.t("List full: %s items").formatted(MarketSettings.MAX_LISTINGS));
    }

    private void select(ListingBook.Entry entry) {
        selected = entry;
        MarketSettings.PriceAlert alert = entry == null ? null : alerts.get(entry.key());
        price = alert == null ? "" : SellLogic.format(alert.price);
        message = "";
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && priceBox != null && getFocused() == priceBox) {
            alert();
            refresh();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------------ mouse

    private int maxScroll() {
        if (columns < 1) return 0;
        int rows = (items.size() + columns - 1) / columns;
        return Math.max(0, rows * (CARD_H + GAP) - GAP - gridH);
    }

    private int cardX(int i) {
        return gridX + i % columns * (cardW + GAP);
    }

    private int cardY(int i) {
        return gridY + i / columns * (CARD_H + GAP) - Math.round(scroll);
    }

    /** Card under the mouse, or -1. */
    private int cardAt(double mx, double my) {
        if (mx < gridX || my < gridY || my >= gridY + gridH) return -1;
        int column = (int) (mx - gridX) / (cardW + GAP), i = (int) (my - gridY + scroll) / (CARD_H + GAP) * columns + column;
        if (column >= columns || i >= items.size()) return -1;
        return mx < cardX(i) + cardW && my < cardY(i) + CARD_H ? i : -1;
    }

    private void dragTo(double my) {
        int thumb = Math.max(12, gridH * gridH / (gridH + maxScroll()));
        double part = (my - gridY - thumb / 2.0) / Math.max(1, gridH - thumb);
        target = scroll = (float) (Math.max(0, Math.min(1, part)) * maxScroll());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        if (button != 0) return false;
        if (maxScroll() > 0 && mx >= gridX + gridW - 7 && mx < gridX + gridW + 2 && my >= gridY && my < gridY + gridH) {
            dragging = true;
            dragTo(my);
            return true;
        }
        int i = cardAt(mx, my);
        if (i < 0) return false;
        Sfx.click();
        ListingBook.Entry entry = items.get(i);
        select(selected != null && selected.key().equals(entry.key()) ? null : entry);
        return true;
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
        target = Math.max(0, Math.min(maxScroll(), target - (float) scrollY * 38));
        return true;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        scroll += (target - scroll) * Math.min(1f, dt * 18f);
        if (Math.abs(target - scroll) < 0.5f) scroll = target;

        backdrop(g);
        g.fill(0, 0, width, height, Theme.veil(0x78000000));
        Market.frame(g, x, y, w, h, L.t("Sell"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        String text = message.isEmpty() ? L.t("Click an item to choose") : message;
        int room = w - 44 - 2 * (TAB + 2);
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room,
                message.isEmpty() ? Market.SOFT : good ? Market.GREEN : Market.RED);
        String count = L.t("Items: %s").formatted(items.size());
        int countRoom = countRight - x - 10;
        if (countRoom > 30) Market.center(g, count, x + 10 + Math.min(countRoom, Ui.width(count)) / 2, y + h - FOOT + 8, countRoom,
                Market.DIM);
        Market.field(g, searchBox);
        list(g, mouseX, mouseY);
        if (selected != null) side(g, x + w - 8 - SIDE, y + HEAD + 4);
    }

    private void list(GuiGraphics g, int mouseX, int mouseY) {
        if (items.isEmpty()) {
            int cx = gridX + gridW / 2, cy = gridY + gridH / 2;
            Market.center(g, L.t("No item found"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, L.t("Try another search or filter."), cx, cy + 4, gridW - 10, Market.DIM);
            return;
        }
        int hover = cardAt(mouseX, mouseY);
        g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
        // Thousands of items: only the visible rows are drawn.
        int pitch = CARD_H + GAP, first = Math.max(0, (int) (scroll / pitch)) * columns,
                end = Math.min(items.size(), first + (gridH / pitch + 2) * columns);
        for (int i = first; i < end; i++) card(g, items.get(i), cardX(i), cardY(i), i == hover);
        g.disableScissor();
        int max = maxScroll();
        if (max > 0) {
            int thumb = Math.max(12, gridH * gridH / (gridH + max)), bx = gridX + gridW - 6;
            int ty = gridY + Math.round((gridH - thumb) * Math.min(1f, scroll / max));
            g.fill(bx, gridY, bx + 6, gridY + gridH, 0x78000000 | Market.LINE & 0xFFFFFF);
            g.fill(bx, ty, bx + 6, ty + thumb, Market.THUMB);
        }
    }

    private void card(GuiGraphics g, ListingBook.Entry entry, int cx, int cy, boolean hover) {
        boolean on = selected != null && entry.key().equals(selected.key()), marked = chosen.contains(entry.key());
        int mode = Settings.get().market.listingMode, fill = on ? Market.PICKED : hover ? Market.HOVER : Market.CARD,
                middle = cx + cardW / 2;
        boolean shown = mode == MarketLogic.ALL || marked == (mode == MarketLogic.ONLY);
        MarketSettings.PriceAlert alert = alerts.get(entry.key());
        Market.box(g, cx, cy, cardW, CARD_H, fill, on ? Market.GOLD : hover ? Market.DIM : marked || alert != null
                ? Market.GOLD_DARK : fill);
        g.renderItem(entry.icon(), middle - 8, cy + 5);
        name(g, entry, middle, cy, shown ? Market.TEXT : Market.DIM);
        g.fill(cx + 3, cy + 38, cx + cardW - 3, cy + 39, Market.LINE);
        String text = shown ? L.t("Shown") : L.t("Hidden");
        if (alert != null) text = "\u2264 " + SellSort.brief(alert.price) + " $";
        Market.center(g, text, middle, cy + 44, cardW - 6, alert != null ? Market.GOLD : shown ? Market.SOFT : Market.RED);
    }

    /** A long name goes over two lines: its end is often what tells two items apart. */
    private void name(GuiGraphics g, ListingBook.Entry entry, int middle, int cy, int color) {
        int room = cardW - 6;
        List<FormattedCharSequence> lines = entry.key().startsWith(MarketLogic.ANY) || Ui.width(entry.name()) <= room ? List.of()
                : Ui.split(entry.name(), (int) (room / SMALL));
        if (lines.size() < 2) {
            SmeltScreen.name(g, entry.shown(), middle, cy + 25, room, color);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(middle, cy + 22, 0);
        g.pose().scale(SMALL, SMALL, 1f);
        for (int i = 0; i < 2; i++) g.drawString(Ui.font(), lines.get(i), -Ui.font().width(lines.get(i)) / 2, i * 10, color, true);
        g.pose().popPose();
    }

    private void side(GuiGraphics g, int sx, int top) {
        int middle = sx + SIDE / 2, bx = sx + 6, bw = SIDE - 12, by = top + (tall() ? 58 : 24);
        Market.box(g, sx, top, SIDE, y + h - FOOT - 4 - top, Market.PANEL, Market.LINE);
        g.fill(sx + 1, top, sx + SIDE - 1, top + 2, Market.GOLD);
        if (tall()) {
            g.pose().pushPose();
            g.pose().translate(middle - 16, top + 6, 0);
            g.pose().scale(2f, 2f, 1f);
            g.renderItem(selected.icon(), 0, 0);
            g.pose().popPose();
            SmeltScreen.name(g, selected.shown(), middle, top + 43, bw, Market.TEXT);
        } else {
            g.renderItem(selected.icon(), bx, top + 4);
            SmeltScreen.name(g, selected.shown(), bx + 19 + (bw - 19) / 2, top + 8, bw - 19, Market.TEXT);
        }
        Market.center(g, L.t("Sound if one costs at most:"), middle, by + 22, bw, Market.SOFT);
        Market.field(g, priceBox);
    }
}
