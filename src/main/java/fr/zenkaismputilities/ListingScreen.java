package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Page « Annonces » du menu de vente : quels objets montrer dans le chat quand quelqu'un les met en vente, et à partir de
 * quel prix à l'unité un son prévient. Le tri des annonces reste le travail de ListingBook.
 */
public final class ListingScreen extends ZScreen {
    static final int TAB = 74;
    private static final int HEAD = 20, FOOT = 24, CARD_H = 58, GAP = 5, SIDE = 146;
    private static final float SMALL = 0.75f;

    private static String search = "";
    private static boolean mine, keys;

    private final boolean fromMarket;
    private List<ListingBook.Entry> all = List.of(), items = List.of();
    /** Clés des objets choisis : relues après chaque changement, jamais à chaque image. */
    private final Set<String> chosen = new HashSet<>();
    private final Map<String, Settings.PriceAlert> alerts = new HashMap<>();
    private ListingBook.Entry selected;
    private String price = "", message = "";
    private boolean good;

    private int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, countRight;
    private float scroll, target;
    private boolean dragging;
    private long last = System.nanoTime();
    private EditBox searchBox, priceBox;

    /** fromMarket : le menu de vente vient de l'hôtel des ventes, Retour y ramène. */
    ListingScreen(boolean fromMarket) {
        super(L.t("Listings", "Annonces"));
        this.fromMarket = fromMarket;
    }

    // ------------------------------------------------------------------ données

    private void refresh() {
        Settings s = Settings.get();
        chosen.clear();
        for (String name : s.listingItems) chosen.add(MarketLogic.key(name));
        String wanted = MarketLogic.key(search);
        List<ListingBook.Entry> shown = new ArrayList<>();
        Set<String> known = new HashSet<>();
        // « Tous les noms avec ce mot », puis les objets, du plus au moins mis en vente. Les choix du joueur ont leur filtre.
        List<String> own = new ArrayList<>(s.listingItems);
        alerts.clear();
        for (Settings.PriceAlert alert : s.priceAlerts) {
            own.add(alert.item);
            alerts.put(MarketLogic.key(alert.item), alert);
        }
        if (!mine) {
            // La carte « Tous avec key » vaut aussi pour les clés que le serveur ajoutera plus tard.
            if (keys && wanted.isEmpty()) add(shown, known, ListingBook.entry(MarketLogic.ANY + "key"), wanted);
            if (!keys && wanted.length() > 1 && !wanted.startsWith(MarketLogic.ANY)) add(shown, known, ListingBook.entry(MarketLogic.ANY + wanted), wanted);
            for (ListingBook.Entry entry : all) if (!keys || entry.key().endsWith("key")) add(shown, known, entry, wanted);
            if (keys) {
                items = shown;
                target = Math.max(0, Math.min(target, maxScroll()));
                return;
            }
        }
        // À la fin, un choix qui n'est pas dans la liste (un mot, un ancien nom) : il reste visible pour être retiré.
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

    // ------------------------------------------------------------------ boutons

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
        String[] modes = {L.t("Show all", "Tout montrer"), L.t("Hide chosen", "Cacher choisis"), L.t("Only chosen", "Choisis seulement")};
        String[] tips = {L.t("Every listing shows in the chat.", "Toutes les mises en vente s'affichent dans le chat."),
                L.t("The chosen items no longer show in the chat when someone lists them.", "Les objets choisis ne s'affichent plus dans le chat quand quelqu'un les met en vente."),
                L.t("Only the chosen items show in the chat when someone lists them.", "Seuls les objets choisis s'affichent dans le chat quand quelqu'un les met en vente.")};
        int chip = gridW / modes.length;
        for (int i = 0; i < modes.length; i++) {
            int mode = i;
            button(gridX + i * chip, top, i == modes.length - 1 ? gridW - i * chip : chip - 2, () -> modes[mode], () -> s.listingMode = mode)
                    .lit(() -> s.listingMode == mode).tip(tips[i]);
        }
        int mineW = Math.min(100, gridW / 3), keysW = Math.min(64, gridW / 4);
        searchBox = Market.input(gridX, top + 19, gridW - mineW - keysW - 8, L.t("Search", "Recherche"), L.t("Search by name...", "Chercher un nom..."), 40);
        searchBox.setValue(search);
        searchBox.setResponder(text -> {
            search = text;
            target = 0;
            refresh();
        });
        addRenderableWidget(searchBox);
        button(gridX + gridW - mineW - keysW - 4, top + 19, keysW, () -> L.t("Keys", "Clés"), () -> {
            keys = !keys;
            mine = false;
            target = 0;
        }).check().lit(() -> keys).tip(L.t("Only the keys. A new key joins the list the first time someone lists it.",
                "Seulement les clés. Une nouvelle clé rejoint la liste dès que quelqu'un la met en vente."));
        button(gridX + gridW - mineW, top + 19, mineW, () -> L.t("My choices", "Mes choix"), () -> {
            mine = !mine;
            keys = false;
            target = 0;
        }).check().lit(() -> mine).tip(L.t("Only the items you chose, and your price alerts.", "Seulement les objets que tu as choisis, et tes alertes de prix."));
        if (selected != null) initSide(x + w - 8 - SIDE, top);

        button(x + w - 8 - 16, y + 3, 16, () -> L.t("Close", "Fermer"), this::onClose).cross();
        button(x + w - 30 - 2 * (TAB + 2), y + 3, TAB, () -> L.t("Sell", "Vente"), () -> open(new SellScreen(fromMarket))).icon("minecraft:gold_ingot");
        button(x + w - 30 - (TAB + 2), y + 3, TAB, () -> L.t("Listings", "Annonces"), () -> { }).icon("minecraft:bell").lit(() -> true);
        int by = y + h - FOOT + 4, soundW = Math.min(150, (w - 16) / 2);
        button(x + w - 8 - soundW, by, soundW, () -> L.t("Price alerts: %s", "Alertes de prix : %s").formatted(ConfigScreen.onOff(s.listingAlert)), () -> s.listingAlert = !s.listingAlert)
                .check().lit(() -> s.listingAlert).tip(L.t(
                        "A sound when an item is listed at your price or less, for one item. Pick the sound in the mod menu > Customize.",
                        "Un son quand un objet est mis en vente à ton prix ou moins, à l'unité. Choisis le son dans le menu du mod > Personnalisation."));
        button(x + w - 8 - soundW - 58, by, 54, () -> L.t("Back", "Retour"), () -> open(new SellScreen(fromMarket)));
        countRight = x + w - 8 - soundW - 64;
        refresh();
        scroll = target;
    }

    /** Vrai si la colonne de droite a la place d'une grande icône. */
    private boolean tall() {
        return h - HEAD - FOOT - 8 >= 166;
    }

    private void initSide(int sx, int top) {
        ListingBook.Entry entry = selected;
        Settings s = Settings.get();
        int bx = sx + 6, bw = SIDE - 12, by = top + (tall() ? 58 : 24);
        button(bx, by, bw, () -> s.listingMode == MarketLogic.ONLY ? L.t("Show in the chat", "Montrer dans le chat") : L.t("Hide in the chat", "Cacher du chat"), () -> choose(entry))
                .check().lit(() -> chosen.contains(entry.key())).tip(L.t(
                        "For the message sent when someone lists this item.", "Pour le message envoyé quand quelqu'un met cet objet en vente."));
        priceBox = Market.input(bx, by + 34, bw - 34, L.t("Price", "Prix"), L.t("Price: 8M, 500k", "Prix : 8M, 500k"), 24);
        priceBox.setValue(price);
        priceBox.setResponder(text -> price = text);
        addRenderableWidget(priceBox);
        button(bx + bw - 30, by + 34, 30, () -> "OK", this::alert).lit(() -> {
            Settings.PriceAlert alert = alerts.get(entry.key());
            return SellLogic.parsePrice(price) != (alert == null ? -1 : alert.price);
        }).tip(L.t("Rings when one costs this price or less. For a stack, the price is divided by the quantity.",
                "Sonne quand un seul coûte ce prix ou moins. Pour un stack, le prix est divisé par la quantité."));
        button(bx, by + 53, bw, () -> L.t("Remove the alert", "Retirer l'alerte"), () -> {
            s.priceAlerts.remove(alerts.get(entry.key()));
            priceBox.setValue("");
            message = "";
        }).usable(() -> alerts.containsKey(entry.key()));
    }

    // ------------------------------------------------------------------ actions

    private void choose(ListingBook.Entry entry) {
        Settings s = Settings.get();
        boolean removed = s.listingItems.removeIf(name -> MarketLogic.key(name).equals(entry.key()));
        if (removed) return;
        if (s.listingItems.size() >= Settings.MAX_LISTINGS) {
            full();
            return;
        }
        s.listingItems.add(0, entry.name());
        // Choisir un objet doit tout de suite avoir un effet.
        if (s.listingMode == MarketLogic.ALL) s.listingMode = MarketLogic.HIDE;
    }

    private void alert() {
        long value = SellLogic.parsePrice(price);
        if (value < 1) {
            say(false, L.t("Invalid price", "Prix invalide"));
            return;
        }
        Settings s = Settings.get();
        Settings.PriceAlert alert = alerts.get(selected.key());
        if (alert == null) {
            if (s.priceAlerts.size() >= Settings.MAX_LISTINGS) {
                full();
                return;
            }
            s.priceAlerts.add(0, alert = new Settings.PriceAlert(selected.name(), value));
        }
        alert.price = value;
        s.listingAlert = true;
        priceBox.setValue(SellLogic.format(value));
        say(true, L.t("Alert at %s $ or less", "Alerte à %s $ ou moins").formatted(SellLogic.format(value)));
        Sfx.play(Sfx.Slot.MARKET);
    }

    private void full() {
        say(false, L.t("List full: %s items", "Liste pleine : %s objets").formatted(Settings.MAX_LISTINGS));
    }

    private void select(ListingBook.Entry entry) {
        selected = entry;
        Settings.PriceAlert alert = entry == null ? null : alerts.get(entry.key());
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

    // ------------------------------------------------------------------ souris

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

    /** Carte sous la souris, ou -1. */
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

    // ------------------------------------------------------------------ dessin

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        scroll += (target - scroll) * Math.min(1f, dt * 18f);
        if (Math.abs(target - scroll) < 0.5f) scroll = target;

        backdrop(g);
        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, L.t("Sell", "Vente"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        String text = message.isEmpty() ? L.t("Click an item to choose", "Clique un objet pour choisir") : message;
        int room = w - 44 - 2 * (TAB + 2);
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, message.isEmpty() ? Market.SOFT : good ? Market.GREEN : Market.RED);
        String count = L.t("Items: %s", "Objets : %s").formatted(items.size());
        int countRoom = countRight - x - 10;
        if (countRoom > 30) Market.center(g, count, x + 10 + Math.min(countRoom, Ui.width(count)) / 2, y + h - FOOT + 8, countRoom, Market.DIM);
        Market.field(g, searchBox);
        list(g, mouseX, mouseY);
        if (selected != null) side(g, x + w - 8 - SIDE, y + HEAD + 4);
    }

    private void list(GuiGraphics g, int mouseX, int mouseY) {
        if (items.isEmpty()) {
            int cx = gridX + gridW / 2, cy = gridY + gridH / 2;
            Market.center(g, L.t("No item found", "Aucun objet trouvé"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, L.t("Try another search or filter.", "Essaie une autre recherche ou un autre filtre."), cx, cy + 4, gridW - 10, Market.DIM);
            return;
        }
        int hover = cardAt(mouseX, mouseY);
        g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
        // Des milliers d'objets : seules les lignes visibles sont dessinées.
        int pitch = CARD_H + GAP, first = Math.max(0, (int) (scroll / pitch)) * columns, end = Math.min(items.size(), first + (gridH / pitch + 2) * columns);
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
        int mode = Settings.get().listingMode, fill = on ? Market.PICKED : hover ? Market.HOVER : Market.CARD, middle = cx + cardW / 2;
        boolean shown = mode == MarketLogic.ALL || marked == (mode == MarketLogic.ONLY);
        Settings.PriceAlert alert = alerts.get(entry.key());
        Market.box(g, cx, cy, cardW, CARD_H, fill, on ? Market.GOLD : hover ? Market.DIM : marked || alert != null ? Market.GOLD_DARK : fill);
        g.renderItem(entry.icon(), middle - 8, cy + 5);
        name(g, entry, middle, cy, shown ? Market.TEXT : Market.DIM);
        g.fill(cx + 3, cy + 38, cx + cardW - 3, cy + 39, Market.LINE);
        String text = shown ? L.t("Shown", "Affiché") : L.t("Hidden", "Masqué");
        if (alert != null) text = "\u2264 " + SellSort.brief(alert.price) + " $";
        Market.center(g, text, middle, cy + 44, cardW - 6, alert != null ? Market.GOLD : shown ? Market.SOFT : Market.RED);
    }

    /** Un long nom passe sur deux lignes : c'est souvent sa fin qui distingue deux objets. */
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
        Market.center(g, L.t("Sound if one costs at most:", "Son si un seul coûte au plus :"), middle, by + 22, bw, Market.SOFT);
        Market.field(g, priceBox);
    }
}
