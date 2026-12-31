package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Historique des planètes détruites, dans le style du menu de vente : par planète, par loot, ou dans l'ordre. */
public final class PlanetScreen extends ZScreen {
    private static final int HEAD = 20, FOOT = 24, GAP = 5, SIDE = 146, PLANETS = 0, LOOT = 1, HISTORY = 2;
    /** Jours de chaque période ; 0 : tout. */
    private static final int[] DAYS = {1, 7, 30, 0};
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm"), DAY = DateTimeFormatter.ofPattern("dd/MM HH:mm"),
            YEAR = DateTimeFormatter.ofPattern("dd/MM/yy");
    private static int view, period = 3;

    /** Une carte. key : nom de la planète ou de l'objet dans le chat. count à 0 : planète jamais détruite. */
    private record Card(String key, long count) {}

    /** Une ligne de l'historique, textes déjà prêts. */
    private record Line(Planets.Entry entry, String when, List<Map.Entry<String, Integer>> loot) {}

    private final List<Card> cards = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final Map<String, PlanetLogic.Total> planets = new LinkedHashMap<>();
    private final PlanetLogic.Total all = new PlanetLogic.Total();
    /** Carte ouverte à droite, ou null. item : c'est un objet, pas une planète. */
    private String selected;
    private boolean item, dragging;
    private int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, countRight, version = -1;
    private LocalDate today;
    private float scroll, target;
    private long last = System.nanoTime();

    public PlanetScreen(int wanted) {
        this();
        view = wanted;
    }

    /** Onglets communs avec les Dragon Balls, qui sont le dernier. */
    static String[] views() {
        return new String[]{L.t("Planets", "Planètes"), L.t("Loot", "Loots"), L.t("History", "Historique"), "Dragon Balls"};
    }

    public PlanetScreen() {
        super(L.t("Destroyed planets", "Planètes détruites"));
    }

    // ------------------------------------------------------------------ calcul

    private static ZoneId zone() {
        return ZoneId.systemDefault();
    }

    /** Seulement quand l'historique, la vue ou le jour change, jamais à chaque image. */
    private void compute() {
        List<Planets.Entry> entries = Planets.entries();
        version = Planets.version();
        today = LocalDate.now(zone());
        cards.clear();
        lines.clear();
        planets.clear();
        all.loot.clear();
        all.times = 0;
        long from = DAYS[period] == 0 ? Long.MIN_VALUE : today.minusDays(DAYS[period] - 1).atStartOfDay(zone()).toInstant().toEpochMilli();
        for (int i = entries.size() - 1; i >= 0; i--) {
            Planets.Entry e = entries.get(i);
            if (e.t < from) continue;
            planets.computeIfAbsent(e.p, k -> new PlanetLogic.Total()).add(e.t, e.l);
            all.add(e.t, e.l);
            if (view != HISTORY) continue;
            List<Map.Entry<String, Integer>> loot = new ArrayList<>(e.l.entrySet());
            loot.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
            lines.add(new Line(e, when(e.t), loot));
        }
        if (view == PLANETS) {
            planets.forEach((name, total) -> cards.add(new Card(name, total.times)));
            cards.sort((a, b) -> a.count() != b.count() ? Long.compare(b.count(), a.count()) : a.key().compareToIgnoreCase(b.key()));
            // Celles du radar qui manquent encore, à la fin.
            if (DAYS[period] == 0) Settings.get().planetStyles.keySet().stream().filter(name -> !planets.containsKey(name))
                    .sorted(String.CASE_INSENSITIVE_ORDER).forEach(name -> cards.add(new Card(name, 0)));
        } else if (view == LOOT) {
            for (Map.Entry<String, Long> e : all.sorted()) cards.add(new Card(e.getKey(), e.getValue()));
        }
        target = Math.max(0, Math.min(target, maxScroll()));
    }

    private String when(long time) {
        LocalDateTime at = LocalDateTime.ofInstant(Instant.ofEpochMilli(time), zone());
        if (at.toLocalDate().equals(today)) return at.format(HOUR);
        return at.format(at.getYear() == today.getYear() ? DAY : YEAR);
    }

    // ------------------------------------------------------------------ boutons

    private Market.Button button(int bx, int by, int bw, Supplier<String> label, Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, 16, label, () -> {
            setFocused(null);
            action.run();
        }));
    }

    private void show(int wantedView, int wantedPeriod) {
        view = wantedView;
        period = wantedPeriod;
        selected = null;
        target = scroll = 0;
        rebuildWidgets();
    }

    private void select(String key, boolean isItem) {
        boolean same = key.equals(selected) && item == isItem;
        selected = same ? null : key;
        item = isItem;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        w = Math.min(460, width - 16);
        h = Math.min(295, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        int top = y + HEAD + 4;
        gridX = x + 8;
        gridW = w - 16 - (selected == null ? 0 : SIDE + 6);
        gridY = top + 20;
        gridH = y + h - FOOT - 4 - gridY;
        int step = view == HISTORY ? gridW : 68;
        columns = view == HISTORY ? 1 : Math.max(1, Math.min(6, (gridW - 8 + GAP) / (step + GAP)));
        cardW = (gridW - 8 - (columns - 1) * GAP) / columns;

        String[] views = views();
        String[] periods = {L.t("Today", "Aujourd'hui"), L.t("7 days", "7 jours"), L.t("30 days", "30 jours"), L.t("All", "Tout")};
        int chip = (w - 16 - 10) / 8;
        for (int i = 0; i < views.length; i++) {
            int which = i;
            button(gridX + i * chip, top, chip, () -> views[which], () -> {
                if (which == 3) open(new DragonScreen());
                else show(which, period);
            }).lit(() -> view == which);
        }
        for (int i = 0; i < periods.length; i++) {
            int which = i;
            button(x + w - 8 - (periods.length - i) * chip, top, chip, () -> periods[which], () -> show(view, which)).lit(() -> period == which);
        }
        button(x + w - 8 - 16, y + 3, 16, () -> L.t("Close", "Fermer"), this::onClose).cross();
        int by = y + h - FOOT + 4;
        Settings s = Settings.get();
        button(x + w - 8 - 110, by, 110, () -> L.t("Tracker: %s", "Suivi : %s").formatted(ConfigScreen.onOff(s.planetTracker)),
                () -> s.planetTracker = !s.planetTracker).check().lit(() -> s.planetTracker)
                .tip(L.t("Adds each planet you destroy, and its loot, to this history.", "Ajoute à cet historique chaque planète que tu détruis, avec son loot."));
        button(x + w - 8 - 110 - 58, by, 54, () -> L.t("Back", "Retour"), () -> open(new ToolsScreen()));
        countRight = x + w - 8 - 110 - 64;
        compute();
        scroll = target;
    }

    @Override
    public void tick() {
        if (version != Planets.version() || !LocalDate.now(zone()).equals(today)) compute();
    }

    // ------------------------------------------------------------------ souris

    private int rowH() {
        return view == HISTORY ? 22 : 56;
    }

    private int count() {
        return view == HISTORY ? lines.size() : cards.size();
    }

    private int maxScroll() {
        if (columns < 1) return 0;
        int rows = (count() + columns - 1) / columns, gap = view == HISTORY ? 2 : GAP;
        return Math.max(0, rows * (rowH() + gap) - gap - gridH);
    }

    private int pitch() {
        return rowH() + (view == HISTORY ? 2 : GAP);
    }

    private int cardX(int i) {
        return gridX + i % columns * (cardW + GAP);
    }

    private int cardY(int i) {
        return gridY + i / columns * pitch() - Math.round(scroll);
    }

    private int cardAt(double mx, double my) {
        if (mx < gridX || my < gridY || my >= gridY + gridH) return -1;
        int column = (int) (mx - gridX) / (cardW + GAP), i = (int) (my - gridY + scroll) / pitch() * columns + column;
        if (column >= columns || i >= count()) return -1;
        return mx < cardX(i) + cardW && my < cardY(i) + rowH() ? i : -1;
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
        if (view == HISTORY) select(lines.get(i).entry().p, false);
        else select(cards.get(i).key(), view == LOOT);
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

        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, L.t("Planets", "Planètes"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        boolean on = Settings.get().planetTracker;
        String text = on ? L.t("The planets you destroyed and their loot", "Les planètes que tu as détruites et leurs loots")
                : L.t("The tracker is off: new planets are not counted", "Le suivi est désactivé : les nouvelles planètes ne comptent pas");
        int room = w - 44;
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, on ? Market.SOFT : Market.GOLD);

        String count = L.t("Destroyed: %s (%s different)", "Détruites : %s (%s différentes)").formatted(all.times, planets.size());
        int countRoom = countRight - x - 10;
        if (countRoom > 30) {
            Market.center(g, count, x + 10 + Math.min(countRoom, Ui.width(count)) / 2, y + h - FOOT + 8, countRoom, Market.TEXT);
        }
        list(g, mouseX, mouseY);
        if (selected != null) side(g, x + w - 8 - SIDE, gridY);
    }

    private void list(GuiGraphics g, int mouseX, int mouseY) {
        if (count() == 0) {
            int cx = gridX + gridW / 2, cy = gridY + gridH / 2;
            Market.center(g, DAYS[period] == 0 ? L.t("No planet destroyed yet", "Aucune planète détruite pour l'instant")
                    : L.t("No planet destroyed in this period", "Aucune planète détruite sur cette période"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, L.t("Destroy one in the galaxy: it appears here with its loot.",
                    "Détruis-en une dans la galaxie : elle apparaît ici avec son loot."), cx, cy + 4, gridW - 10, Market.DIM);
            return;
        }
        int hover = cardAt(mouseX, mouseY);
        g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
        // Un long historique ne dessine que ses lignes visibles.
        int first = Math.max(0, (int) (scroll / pitch()) * columns), end = Math.min(count(), first + (gridH / pitch() + 2) * columns);
        for (int i = first; i < end; i++) {
            if (view == HISTORY) line(g, lines.get(i), cardX(i), cardY(i), i == hover);
            else card(g, cards.get(i), cardX(i), cardY(i), i == hover);
        }
        g.disableScissor();
        int max = maxScroll();
        if (max > 0) {
            int thumb = Math.max(12, gridH * gridH / (gridH + max)), bx = gridX + gridW - 6;
            int ty = gridY + Math.round((gridH - thumb) * Math.min(1f, scroll / max));
            g.fill(bx, gridY, bx + 6, gridY + gridH, 0x78000000 | Market.LINE & 0xFFFFFF);
            g.fill(bx, ty, bx + 6, ty + thumb, Market.THUMB);
        }
    }

    private void card(GuiGraphics g, Card card, int cx, int cy, boolean hover) {
        boolean on = card.key().equals(selected), never = card.count() == 0;
        int fill = on ? Market.PICKED : hover ? Market.HOVER : Market.CARD, middle = cx + cardW / 2;
        Market.box(g, cx, cy, cardW, 56, fill, on ? Market.GOLD : hover ? Market.DIM : never ? fill : Market.GOLD_DARK);
        if (view == LOOT) loot(g, card.key(), middle - 8, cy + 6);
        else {
            if (never) g.setColor(0.35f, 0.35f, 0.35f, 1f);
            Ui.drawIcon(g, Planets.icon(card.key()), middle - 8, cy + 6);
            if (never) g.setColor(1f, 1f, 1f, 1f);
        }
        Component name = view == LOOT ? Planets.itemName(card.key()) : Ui.text(card.key());
        SmeltScreen.name(g, name, middle, cy + 27, cardW - 6, never ? Market.DIM : Market.TEXT);
        g.fill(cx + 3, cy + 39, cx + cardW - 3, cy + 40, Market.LINE);
        Market.center(g, never ? L.t("Never", "Jamais") : view == LOOT ? PlanetLogic.compact(card.count()) : "x" + card.count(),
                middle, cy + 44, cardW - 6, never ? Market.DIM : Market.GOLD);
    }

    private void line(GuiGraphics g, Line line, int cx, int cy, boolean hover) {
        Planets.Entry e = line.entry();
        boolean on = e.p.equals(selected) && !item;
        Market.box(g, cx, cy, cardW, 22, on ? Market.PICKED : hover ? Market.HOVER : Market.CARD, on ? Market.GOLD : hover ? Market.DIM : Market.LINE);
        Market.center(g, line.when(), cx + 34, cy + 7, 60, Market.DIM);
        Ui.drawIcon(g, Planets.icon(e.p), cx + 68, cy + 3);
        // La part n'est dite que si d'autres joueurs ont aidé.
        String name = e.s < 100 ? e.p + " " + e.s + "%" : e.p;
        int nameRoom = Math.min(90, cardW / 4), named = Math.min(nameRoom, Ui.width(name));
        Market.center(g, name, cx + 88 + named / 2, cy + 7, nameRoom, Market.TEXT);
        int lx = cx + 94 + nameRoom;
        for (Map.Entry<String, Integer> loot : line.loot()) {
            String n = PlanetLogic.compact(loot.getValue());
            int need = 18 + Ui.width(n) + 5;
            if (lx + need > cx + cardW - 2) {
                Market.draw(g, "...", Math.min(lx, cx + cardW - 12), cy + 7, Market.DIM);
                break;
            }
            loot(g, loot.getKey(), lx, cy + 3);
            Market.draw(g, n, lx + 18, cy + 7, Market.SOFT);
            lx += need;
        }
    }

    private static void loot(GuiGraphics g, String name, int ix, int iy) {
        ItemStack stack = Planets.item(name);
        if (stack.isEmpty()) Ui.drawIcon(g, "minecraft:chest", ix, iy);
        else g.renderItem(stack, ix, iy);
    }

    /** Une planète et tout ce qu'elle a donné, ou un objet et les planètes qui le donnent. */
    private void side(GuiGraphics g, int sx, int top) {
        int bottom = y + h - FOOT - 4, middle = sx + SIDE / 2, bx = sx + 6, bw = SIDE - 12, line = top + 56;
        Market.box(g, sx, top, SIDE, bottom - top, Market.PANEL, Market.LINE);
        g.fill(sx + 1, top, sx + SIDE - 1, top + 2, Market.GOLD);
        g.pose().pushPose();
        g.pose().translate(middle - 16, top + 6, 0);
        g.pose().scale(2f, 2f, 1f);
        if (item) loot(g, selected, 0, 0);
        else Ui.drawIcon(g, Planets.icon(selected), 0, 0);
        g.pose().popPose();
        SmeltScreen.name(g, item ? Planets.itemName(selected) : Ui.text(selected), middle, top + 42, bw, Market.TEXT);
        if (item) {
            long total = all.loot.getOrDefault(selected, 0L);
            Market.pair(g, L.t("Total", "Total"), "" + total, bx, line, bw, Market.GOLD);
            g.fill(bx, line + 12, bx + bw, line + 13, Market.LINE);
            List<Map.Entry<String, PlanetLogic.Total>> from = new ArrayList<>(planets.entrySet());
            from.removeIf(e -> !e.getValue().loot.containsKey(selected));
            from.sort((a, b) -> Long.compare(b.getValue().loot.get(selected), a.getValue().loot.get(selected)));
            line += 18;
            for (int i = 0; i < from.size(); i++, line += 12) {
                if (more(g, from.size() - i, middle, line, bottom)) return;
                Market.pair(g, from.get(i).getKey(), PlanetLogic.compact(from.get(i).getValue().loot.get(selected)), bx, line, bw, Market.TEXT);
            }
            return;
        }
        PlanetLogic.Total total = planets.get(selected);
        Market.pair(g, L.t("Destroyed", "Détruite"), "x" + (total == null ? 0 : total.times), bx, line, bw, Market.GOLD);
        if (total == null) return;
        Market.pair(g, L.t("Last time", "Dernière fois"), when(total.last), bx, line + 12, bw, Market.SOFT);
        g.fill(bx, line + 24, bx + bw, line + 25, Market.LINE);
        line += 29;
        List<Map.Entry<String, Long>> loot = total.sorted();
        for (int i = 0; i < loot.size(); i++, line += 17) {
            if (more(g, loot.size() - i, middle, line, bottom)) return;
            String n = PlanetLogic.compact(loot.get(i).getValue());
            loot(g, loot.get(i).getKey(), bx, line - 1);
            int room = bw - 26 - Ui.width(n), named = Math.min(room, Ui.font().width(Planets.itemName(loot.get(i).getKey())));
            SmeltScreen.name(g, Planets.itemName(loot.get(i).getKey()), bx + 20 + named / 2, line + 3, room, Market.SOFT);
            Market.draw(g, n, bx + bw - Ui.width(n), line + 3, Market.TEXT);
        }
    }

    /** Plus de place pour tout : combien il en reste. */
    private static boolean more(GuiGraphics g, int left, int middle, int line, int bottom) {
        if (line + (left > 1 ? 28 : 14) <= bottom) return false;
        if (left == 1 && line + 12 <= bottom) return false;
        Market.center(g, "+" + left, middle, line + 2, 60, Market.DIM);
        return true;
    }
}
