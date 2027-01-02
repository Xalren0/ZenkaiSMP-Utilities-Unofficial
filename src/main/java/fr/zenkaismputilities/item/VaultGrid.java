package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;

/** Auto vault page: the vault of each item of the list, and the vaults left out of the automatic storage. */
final class VaultGrid {
    private static final int COLUMNS = 10;
    /** Width of the vault number at the end of a row. */
    static final int CHIP = 52;

    private int x, y, cell;

    void place(int left, int top, int width) {
        x = left;
        y = top;
        cell = Math.min(20, width / COLUMNS);
    }

    private int at(double mx, double my) {
        if (mx < x || my < y || mx >= x + COLUMNS * cell) return 0;
        int number = (int) (my - y) / cell * COLUMNS + (int) (mx - x) / cell + 1;
        return number <= ItemSettings.MAX_VAULT ? number : 0;
    }

    boolean click(double mx, double my) {
        int number = at(mx, my);
        if (number == 0) return false;
        Set<Integer> skip = Settings.get().item.vaultSkip;
        if (!skip.remove(number)) skip.add(number);
        return true;
    }

    /** Gold: used. Red: left out. Dark number: the player does not have this vault (known once /vault was read). */
    void draw(GuiGraphics g, int mouseX, int mouseY) {
        Set<Integer> skip = Settings.get().item.vaultSkip;
        int over = at(mouseX, mouseY);
        for (int number = 1; number <= ItemSettings.MAX_VAULT; number++) {
            int left = x + (number - 1) % COLUMNS * cell, top = y + (number - 1) / COLUMNS * cell;
            boolean out = skip.contains(number), known = VaultRun.OWNED.isEmpty() || VaultRun.OWNED.contains(number);
            Market.box(g, left, top, cell - 2, cell - 2, number == over ? Market.HOVER : out || !known ? Market.CARD : Market.GOLD_DARK,
                    out ? Market.RED : known ? Market.GOLD : Market.LINE);
            Market.center(g, "" + number, left + (cell - 2) / 2, top + (cell - 10) / 2, cell - 4,
                    out ? Market.RED : known ? Market.TEXT : Market.DIM);
        }
    }

    int bottom() {
        return y + (ItemSettings.MAX_VAULT + COLUMNS - 1) / COLUMNS * cell;
    }

    // ------------------------------------------------------------------ vault of an item

    static void chip(GuiGraphics g, ItemList.Rule rule, int right, int top, boolean on) {
        int left = right - CHIP;
        g.fill(left, top + 1, left + 1, top + 17, Market.LINE);
        Market.center(g, rule.vault == 0 ? L.t("Any") : "#" + rule.vault, left + CHIP / 2, top + 5, CHIP - 20,
                rule.vault == 0 ? Market.DIM : Market.GOLD);
        if (!on) return;
        if (rule.vault > 0) Market.draw(g, "<", left + 4, top + 5, Market.SOFT);
        if (rule.vault < ItemSettings.MAX_VAULT) Market.draw(g, ">", right - 9, top + 5, Market.SOFT);
    }

    static void turn(ItemList.Rule rule, int by) {
        rule.vault = Math.max(0, Math.min(ItemSettings.MAX_VAULT, rule.vault + by));
        VaultRun.LIST.store();
    }
}
