package fr.zenkaismputilities.craft;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.item.ChestBook;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.menu.ToolsScreen;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.menu.ToolsScreen;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.world.PlanetLogic;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;

/**
 * Workshop: smelting (SmeltEngine), packing into blocks and recipes (BlockEngine), chest counts (ChestBook), with the same cards. The
 * engine of the tab does the work; for blocks, quantities are blocks.
 */
public final class SmeltScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, CARD_H = 70, GAP = 5, SIDE = 146, TAB = 64;
    /** Step of the - and + buttons; 0: a whole stack. */
    private static final int[] STEPS = {0, 32, 16, 8, 1};
    private static int unit;

    /** What a tab asks from its engine. */
    private record Work(BooleanSupplier running, Supplier<String> status, Supplier<List<SmeltEngine.Entry>> entries, Runnable refresh,
                        Function<Boolean, Integer> total, Consumer<Boolean> start, Consumer<String> stop) {}

    private static final Work[] WORKS = {
            new Work(SmeltEngine::running, SmeltEngine::status, SmeltEngine::entries, SmeltEngine::refresh, SmeltEngine::total,
            SmeltEngine::start, SmeltEngine::stop),
            new Work(BlockEngine::running, BlockEngine::status, BlockEngine::entries, BlockEngine::refresh, BlockEngine::total,
            BlockEngine::start, BlockEngine::stop),
            new Work(BlockEngine::running, BlockEngine::status, CraftBook::cards, CraftBook::refresh, CraftBook::total,
            BlockEngine::startSaved, BlockEngine::stop),
            new Work(() -> false, () -> "", ChestBook::cards, ChestBook::refresh, all -> 0, all -> {}, why -> {})};
    public static final int SMELT = 0, BLOCKS = 1, RECIPES = 2, STOCK = 3;
    private static int tab;

    private SmeltEngine.Entry selected;
    /** Slide of the cards on tab change: 1 at the start, 0 in place. */
    private float slide;
    private int from;
    private boolean confirmAll, confirmDelete, wasRunning, dragging, typing;
    private int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, countRight;
    private float scroll, target;
    private long last = System.nanoTime();
    private EditBox amountBox, searchBox;

    public SmeltScreen() {
        this(tab);
    }

    public SmeltScreen(int opened) {
        super(L.t("Workshop"));
        tab = opened;
        SmeltEngine.forgetRecipes();
        BlockEngine.forgetRecipes();
    }

    private static Work work() {
        return WORKS[tab];
    }

    private void turn(int wanted) {
        if (wanted == tab) return;
        from = wanted > tab ? 1 : -1;
        slide = 1;
        tab = wanted;
        selected = null;
        confirmAll = false;
        target = scroll = 0;
        rebuildWidgets();
    }

    private static boolean idle() {
        return !SmeltEngine.running() && !BlockEngine.running();
    }

    private static List<SmeltEngine.Entry> entries() {
        return work().entries().get();
    }

    /** Called on every tick and after each action, never on every frame. */
    private void refresh() {
        int before = work().total().apply(true);
        work().refresh().run();
        // An inventory change cancels the pending confirmation.
        if (before != work().total().apply(true)) confirmAll = false;
        if (selected != null && !entries().contains(selected)) {
            selected = null;
            rebuildWidgets();
            return;
        }
        showAmount();
        target = Math.max(0, Math.min(target, maxScroll()));
    }

    /** The field follows the buttons, except while the player is writing in it. */
    private void showAmount() {
        if (amountBox == null || selected == null || amountBox.isFocused()) return;
        String text = "" + selected.chosen;
        if (text.equals(amountBox.getValue())) return;
        typing = false;
        amountBox.setValue(text);
        typing = true;
    }

    private Market.Button button(int bx, int by, int bw, Supplier<String> label, Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, 16, label, () -> {
            setFocused(null);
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
        wasRunning = work().running().getAsBoolean();
        work().refresh().run();
        if (!entries().contains(selected)) selected = null;
        amountBox = searchBox = null;

        int top = y + HEAD + 4;
        gridX = x + 8;
        gridW = w - 16 - (selected == null ? 0 : SIDE + 6);
        gridY = top + (tab == SMELT || tab == STOCK ? 20 : 40);
        gridH = y + h - FOOT - 4 - gridY;
        columns = Math.max(1, Math.min(6, (gridW - 8 + GAP) / (68 + GAP)));
        cardW = (gridW - 8 - (columns - 1) * GAP) / columns;
        int label = Ui.width(stepLabel()) + 8, chip = (gridW - label) / STEPS.length;
        if (tab == STOCK) initStock(top);
        else for (int i = 0; i < STEPS.length; i++) {
            int step = i;
            button(gridX + label + i * chip, top, chip, () -> STEPS[step] == 0 ? L.t("Stack") : "x" + STEPS[step], () -> unit = step)
                    .lit(() -> unit == step).tip(L.t("What - and + add or remove on each card."));
        }
        if (tab == BLOCKS) {
            Settings s = Settings.get();
            button(gridX, top + 20, gridW, () -> L.t("Automatic when the inventory is full: %s").formatted(ConfigScreen.onOff(s.autoBlocks)), () -> {
                s.autoBlocks = !s.autoBlocks;
                BlockEngine.retry();
            }).check().lit(() -> s.autoBlocks).tip(L.t(
                    "Inventory full, with more than two slots of items that fit into blocks (ingots, raw ores, gems, coal...): they become blocks by themselves. The first slot kept empty by the server option counts as full. Needs /craft (Patroller rank or higher)."));
        }
        if (tab == RECIPES) {
            button(gridX, top + 20, gridW, () -> L.t("New recipe: open /craft"), () -> {
                onClose();
                if (minecraft.player != null) minecraft.player.connection.sendCommand("craft");
            }).icon("minecraft:crafting_table").usable(() -> idle() && BlockEngine.allowed()).tip(L.t(
                    "Place your recipe on the crafting table, then click Save this recipe above it. Without /craft, any crafting table works."));
        }
        if (selected != null) initSide(x + w - 8 - SIDE, top);
        initFooter();
        refresh();
        scroll = target;
    }

    private void initStock(int top) {
        int part = gridW / 3;
        button(gridX, top, part - 2, () -> L.t("Materials"), () -> show(false)).lit(() -> !ChestBook.showsChests())
                .tip(L.t("Everything you have on you and in your chosen chests."));
        button(gridX + part, top, part - 2, () -> L.t("My chests (%s)").formatted(ChestBook.chests().size()), () -> show(true))
                .lit(() -> ChestBook.showsChests())
                .tip(L.t("To add one: open it, then click the button above it."));
        if (ChestBook.showsChests()) return;
        EditBox search = Market.input(gridX + 2 * part, top, gridW - 2 * part, L.t("Search"), L.t("Search"), 40);
        search.setValue(ChestBook.filter());
        search.setResponder(text -> {
            ChestBook.filter(text);
            target = 0;
        });
        searchBox = addRenderableWidget(search);
    }

    private void show(boolean places) {
        ChestBook.show(places);
        selected = null;
        target = scroll = 0;
        rebuildWidgets();
    }

    private static String stepLabel() {
        return L.t("- and + by:");
    }

    private void initSide(int sx, int top) {
        SmeltEngine.Entry entry = selected;
        confirmDelete = false;
        if (tab == STOCK) {
            if (entry instanceof ChestBook.Place place)
                button(sx + 6, y + h - FOOT - 4 - 20, SIDE - 12, () -> confirmDelete ? L.t("Sure?") : L.t("Stop counting"), () -> {
                if (confirmDelete) ChestBook.forget(place.chest);
                confirmDelete = !confirmDelete;
            }).look(Market.Look.RED);
            return;
        }
        int bx = sx + 6, bw = SIDE - 12, by = top + 88 - lift(), bit = (bw - 3 * 2) / 4, stack = entry.stack.getMaxStackSize();
        amountBox = Market.input(bx, by, bw, L.t("Quantity"), L.t("Quantity"), 6);
        amountBox.setValue("" + entry.chosen);
        amountBox.setResponder(text -> {
            int amount = SmeltLogic.amount(text, entry.have);
            if (typing && amount >= 0) choose(entry, amount);
        });
        typing = true;
        addRenderableWidget(amountBox);
        String[] labels = {"0", "+1", "+" + stack, L.t("All")};
        for (int i = 0; i < labels.length; i++) {
            int which = i;
            button(bx + i * (bit + 2), by + 19, bit, () -> labels[which], () -> choose(entry, switch (which) {
                case 0 -> 0;
                case 1 -> entry.chosen + 1;
                case 2 -> entry.chosen + stack;
                default -> entry.have;
            })).usable(SmeltScreen::idle).tip(tab != SMELT ? L.t("How many to craft.")
                    : L.t("Number of items to smelt."));
        }
        if (entry instanceof CraftBook.Saved recipe) initRecipe(recipe, bx, bw);
    }

    /** Low window: the large picture gives its place to the recipe buttons, and to the ingredient counts. */
    private int lift() {
        return tab == RECIPES && h < (ChestBook.any() ? 268 : 230) ? 34 : 0;
    }

    private void initRecipe(CraftBook.Saved recipe, int bx, int bw) {
        int by = y + h - FOOT - 4 - 20, half = (bw - 2) / 2;
        button(bx, by, half, () -> "Auto", () -> {
            recipe.source.auto = !recipe.source.auto;
            BlockEngine.retry();
        }).check().lit(() -> recipe.source.auto).tip(L.t(
                "Also crafts this recipe by itself when your inventory is full, if Automatic blocks is on. Needs /craft."));
        button(bx + half + 2, by, half, () -> confirmDelete ? L.t("Sure?") : L.t("Delete"), () -> {
            if (confirmDelete) CraftBook.delete(recipe);
            confirmDelete = !confirmDelete;
        }).look(Market.Look.RED).usable(SmeltScreen::idle);
    }

    private void initFooter() {
        button(x + w - 8 - 16, y + 3, 16, () -> L.t("Close"), this::onClose).cross();
        String[] tabs = {L.t("Smelt"), L.t("Blocks"), L.t("Recipes"), L.t("Chests")};
        for (int i = 0; i < tabs.length; i++) {
            int which = i;
            button(x + w - 30 - (tabs.length - i) * (TAB + 2), y + 3, TAB, () -> tabs[which], () -> turn(which))
                    .icon(which == SMELT ? "minecraft:furnace" : which == BLOCKS ? "minecraft:iron_block" : which == RECIPES
                    ? "minecraft:crafting_table" : "minecraft:chest").lit(() -> tab == which);
        }
        int by = y + h - FOOT + 4, bw = Math.min(118, (w - 16 - 54 - 8) / 2), bx = x + w - 8;
        if (tab == STOCK) {
            countRight = bx - 60;
            button(bx - 54, by, 54, () -> L.t("Back"), () -> open(ToolsScreen.back()));
            return;
        }
        if (wasRunning) {
            button(bx - 2 * bw - 4, by, 2 * bw + 4, () -> L.t("STOP"),
                    () -> work().stop().accept(L.t("Stopped"))).look(Market.Look.RED);
        } else {
            button(bx - bw, by, bw, () -> (tab != SMELT ? L.t("Make chosen (%s)") : L.t("Smelt chosen (%s)")).formatted(work().total().apply(false)),
                    () -> work().start().accept(false)).look(Market.Look.GOLD).usable(() -> idle() && work().total().apply(false) > 0)
                    .tip(tab != SMELT ? L.t("Opens /craft in the background and crafts everything. Keep this menu open.")
                            : L.t("Takes each item in hand in turn and sends /smelt. Keep this menu open."));
            button(bx - 2 * bw - 4, by, bw, () -> confirmAll ? L.t("Click again to confirm")
                    : (tab == BLOCKS ? L.t("ALL into blocks (%s)") : tab == RECIPES ? L.t("Make ALL (%s)") : L.t("Smelt ALL (%s)"))
                    .formatted(work().total().apply(true)), () -> {
                if (confirmAll) work().start().accept(true);
                confirmAll = !confirmAll && work().total().apply(true) > 0;
            }).lit(() -> confirmAll).usable(() -> idle() && work().total().apply(true) > 0).tip(L.t(
                    "Everything listed here, except renamed or special items. Asks for a second click."));
        }
        countRight = bx - 2 * bw - 68;
        button(bx - 2 * bw - 62, by, 54, () -> L.t("Back"), () -> open(ToolsScreen.back()));
    }

    private static void choose(SmeltEngine.Entry entry, int amount) {
        if (idle()) entry.chosen = Math.max(0, Math.min(amount, entry.have));
    }

    @Override
    public void tick() {
        refresh();
        if (work().running().getAsBoolean() != wasRunning) rebuildWidgets();
    }

    // ------------------------------------------------------------------ mouse

    private int maxScroll() {
        if (columns < 1) return 0;
        int rows = (entries().size() + columns - 1) / columns;
        return Math.max(0, rows * (CARD_H + GAP) - GAP - gridH);
    }

    private int cardX(int i) {
        return gridX + i % columns * (cardW + GAP) + Math.round(from * slide * slide * gridW * 0.35f);
    }

    private int cardY(int i) {
        return gridY + i / columns * (CARD_H + GAP) - Math.round(scroll);
    }

    private int cardAt(double mx, double my) {
        if (mx < gridX || my < gridY || my >= gridY + gridH) return -1;
        int column = (int) (mx - gridX) / (cardW + GAP), i = (int) (my - gridY + scroll) / (CARD_H + GAP) * columns + column;
        if (column >= columns || i >= entries().size()) return -1;
        return mx < cardX(i) + cardW && my < cardY(i) + CARD_H ? i : -1;
    }

    /** -1 on the - button, 1 on the + button, 0 elsewhere on the card. */
    private int stepAt(int i, double mx, double my) {
        if (tab == STOCK || my < cardY(i) + CARD_H - 17) return 0;
        return mx < cardX(i) + 18 ? -1 : mx >= cardX(i) + cardW - 18 ? 1 : 0;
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
        SmeltEngine.Entry entry = entries().get(i);
        int step = stepAt(i, mx, my), size = STEPS[unit] == 0 ? entry.stack.getMaxStackSize() : STEPS[unit];
        Sfx.click();
        if (step == 0) {
            selected = entry == selected ? null : entry;
            rebuildWidgets();
        } else {
            choose(entry, hasShiftDown() ? (step < 0 ? 0 : entry.have) : entry.chosen + step * size);
            refresh();
        }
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
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int i = cardAt(mouseX, mouseY);
        if (i >= 0 && !(entries().get(i) instanceof ChestBook.Place) && stepAt(i, mouseX, mouseY) == 0)
            g.renderTooltip(Ui.font(), entries().get(i).stack, mouseX, mouseY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        scroll += (target - scroll) * Math.min(1f, dt * 18f);
        if (Math.abs(target - scroll) < 0.5f) scroll = target;
        slide = Math.max(0, slide - dt * 6f);

        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, L.t("Workshop"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        String status = work().status().get(), text = !status.isEmpty() ? status : tab == SMELT ? L.t("What you can smelt")
                : tab == STOCK ? L.t("You and your chests")
                : BlockEngine.allowed() ? tab == RECIPES ? L.t("Your recipes") : L.t("What you can turn into blocks")
                : L.t("No /craft (Patroller rank)");
        int room = w - 44 - WORKS.length * (TAB + 2);
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, status.isEmpty() ? Market.SOFT : Market.GOLD);
        if (tab != STOCK) Market.draw(g, stepLabel(), gridX, y + HEAD + 8, Market.SOFT);

        String count = L.t("Items: %s").formatted(entries().size());
        int countRoom = countRight - x - 10;
        if (countRoom > 30) {
            Market.center(g, count, x + 10 + Math.min(countRoom, Ui.width(count)) / 2, y + h - FOOT + 8, countRoom, Market.DIM);
        }
        if (searchBox != null) Market.field(g, searchBox);
        cards(g, mouseX, mouseY);
        if (selected != null) side(g, x + w - 8 - SIDE, y + HEAD + 4);
    }

    private void cards(GuiGraphics g, int mouseX, int mouseY) {
        if (entries().isEmpty()) {
            int cx = gridX + gridW / 2, cy = gridY + gridH / 2;
            Market.center(g, tab == STOCK ? ChestBook.showsChests() ? L.t("No chest chosen yet") : L.t("Nothing found") : tab == RECIPES
                    ? L.t("No recipe saved yet") : tab == BLOCKS ? L.t("Nothing to turn into blocks")
                    : L.t("Nothing to smelt in your inventory"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, tab == STOCK ? L.t("Open a chest of your base, then click the button above it.")
                    : tab == RECIPES ? L.t("Place one on a crafting table, then click Save this recipe.")
                    : tab == BLOCKS ? L.t("You need at least 9 ingots, gems, coal...")
                    : L.t("Ores, sand, food... Tools and armor are never listed."), cx, cy + 4, gridW - 10, Market.DIM);
            return;
        }
        int hover = cardAt(mouseX, mouseY);
        g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
        for (int i = 0; i < entries().size(); i++) {
            int cy = cardY(i);
            if (cy + CARD_H > gridY && cy < gridY + gridH) card(g, i, cardX(i), cy, i == hover, mouseX, mouseY);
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

    private void card(GuiGraphics g, int i, int cx, int cy, boolean hover, int mouseX, int mouseY) {
        SmeltEngine.Entry entry = entries().get(i);
        boolean on = entry == selected;
        int fill = on ? Market.PICKED : hover ? Market.HOVER : Market.CARD, middle = cx + cardW / 2;
        Market.box(g, cx, cy, cardW, CARD_H, fill,
                on ? Market.GOLD : hover ? Market.DIM : entry.chosen > 0 ? Market.GOLD_DARK : fill);
        if (tab == STOCK) {
            stock(g, entry, cx, cy);
            return;
        }
        // Before, arrow, after; a saved recipe shows its grid.
        if (entry instanceof CraftBook.Saved recipe) grid(g, recipe, middle - 27, cy + 4, 8);
        else g.renderItem(entry.stack, middle - 25, cy + 6);
        arrow(g, middle - 1, cy + 14);
        g.renderItem(entry.result, middle + 12, cy + 6);
        g.renderItemDecorations(Ui.font(), entry.result, middle + 12, cy + 6);
        name(g, entry.stack, middle, cy + 28, cardW - 6);
        g.fill(cx + 3, cy + 43, cx + cardW - 3, cy + 44, Market.LINE);
        if (entry.stored > 0) {
            Market.center(g, L.t("With chests: %s").formatted(entry.stored), middle, cy + 45, cardW - 6, Market.GOLD);
        }
        int step = hover ? stepAt(i, mouseX, mouseY) : 0;
        step(g, "-", cx + 3, cy + CARD_H - 17, step < 0, entry.chosen > 0);
        step(g, "+", cx + cardW - 17, cy + CARD_H - 17, step > 0, entry.chosen < entry.have);
        Market.center(g, entry.chosen + "/" + entry.have, middle, cy + CARD_H - 14, cardW - 38,
                entry.chosen > 0 ? Market.TEXT : Market.DIM);
    }

    /** Material: the total, then on the player and in chests. Chest: its place and the time of the last reading. */
    private void stock(GuiGraphics g, SmeltEngine.Entry entry, int cx, int cy) {
        int middle = cx + cardW / 2;
        g.renderItem(entry.stack, middle - 8, cy + 5);
        ChestBook.Place place = entry instanceof ChestBook.Place p ? p : null;
        if (place == null) name(g, entry.stack, middle, cy + 26, cardW - 6);
        else Market.center(g, place.chest.place(), middle, cy + 26, cardW - 6, Market.TEXT);
        g.fill(cx + 3, cy + 39, cx + cardW - 3, cy + 40, Market.LINE);
        Market.center(g, PlanetLogic.compact(entry.have), middle, cy + 44, cardW - 6, Market.GOLD);
        String detail = place != null ? ChestBook.age(place.chest)
                : L.t("Chests: %s").formatted(PlanetLogic.compact(((ChestBook.Material) entry).kept));
        Market.center(g, detail, middle, cy + 57, cardW - 6, Market.DIM);
    }

    /** Panel of a material (where it is) or of a chest (what it holds). */
    private void stockSide(GuiGraphics g, SmeltEngine.Entry entry, int bx, int bw, int top, int bottom) {
        int row = top + 56;
        if (entry instanceof ChestBook.Place place) {
            ChestBook.Chest chest = place.chest;
            Market.center(g, chest.place(), bx + bw / 2, top + 40, bw, Market.TEXT);
            Market.pair(g, L.t("Last read"), ChestBook.age(chest), bx, row, bw, Market.SOFT);
            Market.pair(g, L.t("World"), chest.d.substring(chest.d.indexOf(':') + 1), bx, row + 13, bw, Market.SOFT);
            row += 30;
            for (ItemStack stack : chest.content()) {
                if (row + 12 > bottom - 22) break;
                Market.pair(g, stack.getHoverName().getString(), "" + chest.count(stack), bx, row, bw, Market.DIM);
                row += 12;
            }
            return;
        }
        name(g, entry.stack, bx + bw / 2, top + 40, bw);
        ChestBook.Material material = (ChestBook.Material) entry;
        Market.pair(g, L.t("On you"), "" + material.own, bx, row, bw, Market.SOFT);
        Market.pair(g, L.t("In your chests"), "" + material.kept, bx, row + 13, bw, Market.SOFT);
        row += 30;
        for (ChestBook.Chest chest : ChestBook.chests()) {
            int count = chest.count(entry.stack);
            if (count == 0) continue;
            if (row + 12 > bottom) break;
            Market.pair(g, chest.place(), "" + count, bx, row, bw, Market.DIM);
            row += 12;
        }
    }

    /** What the player owns of each ingredient, on them and in their chests. */
    private void ingredients(GuiGraphics g, CraftBook.Saved recipe, int bx, int by, int bw, int bottom) {
        for (int i = 0; i < recipe.parts.size() && by + i / 2 * 12 + 9 <= bottom; i++) {
            CraftBook.Part part = recipe.parts.get(i);
            int px = bx + i % 2 * (bw / 2), py = by + i / 2 * 12;
            g.pose().pushPose();
            g.pose().translate(px, py - 1, 0);
            g.pose().scale(0.6f, 0.6f, 1f);
            g.renderItem(part.stack(), 0, 0);
            g.pose().popPose();
            Market.draw(g, PlanetLogic.compact(CraftBook.owned(minecraft.player.getInventory(), part)), px + 12, py, Market.SOFT);
        }
    }

    private static void grid(GuiGraphics g, CraftBook.Saved recipe, int gx, int gy, int cell) {
        for (int i = 0; i < CraftBook.CELLS; i++) {
            int px = gx + i % 3 * cell, py = gy + i / 3 * cell;
            g.fill(px, py, px + cell - 1, py + cell - 1, Market.LINE);
            if (recipe.grid[i].isEmpty()) continue;
            g.pose().pushPose();
            g.pose().translate(px - 0.5f, py - 0.5f, 0);
            g.pose().scale(cell / 16f, cell / 16f, 1f);
            g.renderItem(recipe.grid[i], 0, 0);
            g.pose().popPose();
        }
    }

    private static void arrow(GuiGraphics g, int ax, int ay) {
        g.fill(ax, ay - 1, ax + 7, ay + 1, Market.GOLD);
        for (int i = 0; i < 4; i++) g.fill(ax + 6 + i, ay - 4 + i, ax + 7 + i, ay + 4 - i, Market.GOLD);
    }

    private static void step(GuiGraphics g, String sign, int bx, int by, boolean hover, boolean usable) {
        boolean lit = usable && hover && idle();
        Market.box(g, bx, by, 14, 14, lit ? Market.GOLD : Market.PANEL, lit ? Market.GOLD_DARK : Market.LINE);
        Market.center(g, sign, bx + 7, by + 3, 14, usable && idle() ? Market.TEXT : 0xFF6E6658);
    }

    /** Item name with its colours, shrunk then cut when too long. */
    private static void name(GuiGraphics g, ItemStack stack, int cx, int cy, int room) {
        name(g, stack.getHoverName(), cx, cy, room, Market.TEXT);
    }

    public static void name(GuiGraphics g, Component name, int cx, int cy, int room, int color) {
        int full = Math.max(1, Ui.font().width(name));
        float scale = Math.max(0.7f, Math.min(1f, room / (float) full));
        FormattedText shown = full * scale <= room ? name : FormattedText.composite(
                Ui.font().substrByWidth(name, (int) (room / scale) - Ui.font().width("..")), FormattedText.of(".."));
        g.pose().pushPose();
        g.pose().translate(cx, cy + 4, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(Ui.font(), Language.getInstance().getVisualOrder(shown), -Ui.font().width(shown) / 2, -4, color, true);
        g.pose().popPose();
    }

    private void side(GuiGraphics g, int sx, int top) {
        SmeltEngine.Entry entry = selected;
        int sh = y + h - FOOT - 4 - top, middle = sx + SIDE / 2, bx = sx + 6, bw = SIDE - 12;
        Market.box(g, sx, top, SIDE, sh, Market.PANEL, Market.LINE);
        g.fill(sx + 1, top, sx + SIDE - 1, top + 2, Market.GOLD);
        top -= lift();
        if (lift() == 0) {
            g.pose().pushPose();
            g.pose().translate(middle - 16, top + 5, 0);
            g.pose().scale(2f, 2f, 1f);
            g.renderItem(entry.stack, 0, 0);
            g.pose().popPose();
        }
        if (tab == STOCK) {
            stockSide(g, entry, bx, bw, top, top + sh - 4);
            return;
        }
        name(g, entry.stack, middle, top + 40, bw);
        if (tab != RECIPES) {
            arrow(g, bx + 1, top + 57);
            g.renderItem(entry.result, bx + 14, top + 49);
            name(g, entry.result, bx + 33 + (bw - 33) / 2, top + 53, bw - 33);
        } else {
            Market.pair(g, L.t("Per craft"), "x" + entry.result.getCount(), bx, top + 56, bw, Market.SOFT);
            if (entry.stored > 0) ingredients(g, (CraftBook.Saved) entry, bx, top + 143, bw, y + h - FOOT - 26);
            else if (sh >= 216) grid(g, (CraftBook.Saved) entry, middle - 24, top + 141, 16);
        }
        int stack = entry.stack.getMaxStackSize();
        Market.pair(g, tab == RECIPES ? L.t("Possible") : tab == BLOCKS ? L.t("Possible blocks") : L.t("You have"),
                entry.have + (entry.have >= stack && stack > 1 ? " (" + entry.have / stack + "x" + stack + ")" : ""),
                bx, top + 72, bw, Market.SOFT);
        Market.field(g, amountBox);
        if (88 + 19 + 16 + 14 - lift() + (tab == RECIPES ? 20 : 0) < sh) {
            if (entry.stored > 0) Market.pair(g, L.t("With your chests"), "" + entry.stored, bx, top + 128, bw, Market.GOLD);
            else Market.pair(g, tab != SMELT ? L.t("To make") : L.t("To smelt"), entry.chosen + " / " + entry.have, bx, top + 128, bw,
                    entry.chosen > 0 ? Market.TEXT : Market.DIM);
        }
    }
}
