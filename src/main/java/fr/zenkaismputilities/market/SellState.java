package fr.zenkaismputilities.market;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.world.item.ItemStack;

/** The sale screen, without its buttons or drawing: saved items, player's choices, places of the cards and slots. */
abstract class SellState extends ZScreen {
    static final int HEAD = 20, FOOT = 24, CARD_H = 70, GAP = 5, SIDE = 146, SLOT = 18;

    static String price = "", search = "";
    static int lot = 1;

    /** All the rules, then those to show in the chosen order. */
    List<SellSort.Item> all = new ArrayList<>(), items = new ArrayList<>();
    SellRules.Rule selected;
    /** "Add an item" page, and the chosen inventory slot (-1: none). */
    boolean adding;
    int picked = -1;
    final boolean[] known = new boolean[36];
    String message = "", seen = "", newPrice = "";
    boolean good, confirmAll, confirmForget, wasRunning;
    int chosenLots, allLots;
    long chosenSum, allSum;

    int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, countRight, slotsX, slotsY, formX, formW;
    float scroll, target;
    EditBox searchBox, priceBox;

    SellState() {
        super(L.t("Sell"));
    }

    static SellRules.Rule rule(SellSort.Item item) {
        return SellRules.get().get(item.index());
    }

    final ItemStack inventory(int slot) {
        return minecraft.player == null || slot < 0 ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(slot);
    }

    /** Usual price of the lot being prepared, written short; empty when not enough sellers were seen. */
    final String usualPrice() {
        PriceLogic.Usual usual = PriceBook.of(inventory(picked));
        return usual == null ? "" : PriceLogic.about(PriceLogic.times(usual.usual(), lot));
    }

    static long sum(List<SellRules.Rule> plan) {
        long total = 0;
        for (SellRules.Rule r : plan) total += r.price;
        return total;
    }

    /** Reads the stocks again. Called on every tick and after each action, never on every frame. */
    final void refresh() {
        List<SellRules.Rule> rules = SellRules.get();
        List<SellSort.Item> fresh = new ArrayList<>();
        StringBuilder state = new StringBuilder();
        for (int i = 0; i < rules.size(); i++) {
            SellRules.Rule r = rules.get(i);
            int available = SellEngine.available(r);
            // During the sale, SellEngine counts down the chosen lots.
            if (!SellEngine.running()) r.chosen = Math.max(0, Math.min(r.chosen, available));
            String name = ChatFormatting.stripFormatting(r.stack().getHoverName().getString());
            fresh.add(new SellSort.Item(i, name, r.lot, r.price, available));
            state.append(available).append('/').append(r.price).append(';');
        }
        all = fresh;
        if (!rules.contains(selected)) selected = null;
        List<SellRules.Rule> chosen = SellEngine.plan(false), everything = SellEngine.plan(true);
        chosenLots = chosen.size();
        chosenSum = sum(chosen);
        allLots = everything.size();
        allSum = sum(everything);
        // An inventory change cancels the pending confirmation.
        if (!seen.contentEquals(state)) confirmAll = false;
        seen = state.toString();
        if (adding) {
            for (int i = 0; i < known.length; i++) {
                ItemStack stack = inventory(i);
                known[i] = false;
                if (stack.isEmpty()) continue;
                for (SellRules.Rule r : rules) known[i] |= r.matches(SellRules.Look.of(stack));
            }
        }
        sort();
    }

    final void sort() {
        Settings s = Settings.get();
        items = SellSort.view(all, search, s.market.sellStockOnly, s.market.sellSort, s.market.sellReversed);
        target = Math.max(0, Math.min(target, maxScroll()));
    }

    final void say(boolean good, String text) {
        this.good = good;
        message = text;
    }

    /** Modifies a rule: impossible during a sale. */
    static boolean idle() {
        return !SellEngine.running();
    }

    /** True when the right column has room for a large icon. */
    final boolean tall() {
        return h - HEAD - FOOT - 8 >= 166;
    }

    final void page(boolean add) {
        adding = add;
        picked = -1;
        message = "";
        rebuildWidgets();
    }

    final void select(SellRules.Rule rule) {
        selected = rule;
        newPrice = rule == null ? "" : SellLogic.format(rule.price);
        message = "";
        rebuildWidgets();
    }

    static void choose(SellRules.Rule rule, int lots) {
        if (idle()) rule.chosen = Math.max(0, Math.min(lots, SellEngine.available(rule)));
    }

    final void changePrice() {
        long value = SellLogic.parsePrice(newPrice);
        if (selected == null || !idle()) return;
        if (value < 0) {
            say(false, L.t("Invalid price"));
            return;
        }
        selected.price = value;
        SellRules.store();
        priceBox.setValue(SellLogic.format(value));
        say(true, L.t("New price: %s $").formatted(SellLogic.format(value)));
    }

    final void save() {
        ItemStack stack = inventory(picked);
        long value = SellLogic.parsePrice(price);
        if (!idle()) return;
        if (stack.isEmpty()) say(false, L.t("Pick an item first"));
        else if (value < 0) say(false, L.t("Invalid price"));
        else if (!SellRules.define(stack.copy(), lot, value)) {
            say(false, L.t("This item cannot stack that high"));
        } else {
            say(true, L.t("Saved: lot of %s = %s $")
                    .formatted(lot, SellLogic.format(value)));
            priceBox.setValue("");
        }
    }

    final int maxScroll() {
        if (adding || columns < 1) return 0;
        int rows = (items.size() + columns - 1) / columns;
        return Math.max(0, rows * (CARD_H + GAP) - GAP - gridH);
    }

    final int cardX(int i) {
        return gridX + i % columns * (cardW + GAP);
    }

    final int cardY(int i) {
        return gridY + i / columns * (CARD_H + GAP) - Math.round(scroll);
    }

    /** Card under the mouse, or -1. */
    final int cardAt(double mx, double my) {
        if (adding || mx < gridX || my < gridY || my >= gridY + gridH) return -1;
        int column = (int) (mx - gridX) / (cardW + GAP), row = (int) (my - gridY + scroll) / (CARD_H + GAP);
        int i = row * columns + column;
        if (column >= columns || i >= items.size()) return -1;
        return mx < cardX(i) + cardW && my < cardY(i) + CARD_H ? i : -1;
    }

    /** -1 on the - button, 1 on the + button, 0 elsewhere on the card. */
    final int stepAt(int i, double mx, double my) {
        if (items.get(i).available() < 1 || my < cardY(i) + CARD_H - 17) return 0;
        return mx < cardX(i) + 18 ? -1 : mx >= cardX(i) + cardW - 18 ? 1 : 0;
    }

    final int slotX(int slot) {
        return slotsX + slot % 9 * SLOT;
    }

    /** As in the inventory: the hotbar is at the bottom, slightly apart. */
    final int slotY(int slot) {
        return slot < 9 ? slotsY + 3 * SLOT + 4 : slotsY + (slot / 9 - 1) * SLOT;
    }

    final int slotAt(double mx, double my) {
        for (int i = 0; adding && i < 36; i++) {
            if (mx >= slotX(i) && mx < slotX(i) + SLOT && my >= slotY(i) && my < slotY(i) + SLOT) return i;
        }
        return -1;
    }
}
