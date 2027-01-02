package fr.zenkaismputilities.craft;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.market.SellLogic;
import fr.zenkaismputilities.menu.ToolsScreen;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;

/** Keycraft: the keys of /keyforge to tick, their price, and the start. This menu stays open during the work. */
public final class KeyForgeScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, ROW = 22, PRICE = 62;
    private static final int[] MOST = {0, 1, 5, 10, 25, 50, 100};
    private int x, y, w, h, listY, rows, scroll;
    private List<KeyForge.Recipe> shown = List.of();
    private final List<EditBox> prices = new ArrayList<>();

    public KeyForgeScreen() {
        super(Ui.text("Keycraft").getString());
        // Recipes and locks change with the level: requested on every opening.
        if (!KeyForge.running()) KeyForge.ask();
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        w = Math.min(420, width - 16);
        h = Math.min(230, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        listY = y + HEAD + 26;
        shown = KeyForge.recipes();
        rows = Math.max(1, (y + h - FOOT - 18 - listY) / ROW);
        scroll = Math.max(0, Math.min(scroll, shown.size() - rows));
        int bw = (w - 16 - 8) / 3, by = y + HEAD + 5;
        addRenderableWidget(new Market.Button(x + 8, by, bw, 16, () -> L.t("Sell them"), () -> {
            s.craft.keySell = !s.craft.keySell;
            rebuildWidgets();
        }).lit(() -> s.craft.keySell).check().usable(() -> !KeyForge.running()).tip(L.t(
                "When the keys are made, each one goes to /ah alone, at the price written on its line. It stops if the market is full.")));
        addRenderableWidget(new Market.Button(x + 8 + bw + 4, by, bw, 16, () -> L.t("Only my chests"),
                () -> s.craft.keyMine = !s.craft.keyMine)
                .lit(() -> s.craft.keyMine).check().usable(() -> !KeyForge.running()).tip(L.t(
                        "ON: only the chests counted in your workshop. OFF: every chest, barrel and shulker box you can reach and see from here.")));
        addRenderableWidget(new Market.Button(x + 8 + 2 * (bw + 4), by, bw, 16,
                () -> L.t("Keys") + " : " + (s.craft.keyMost == 0 ? L.t("As many as possible") : "" + s.craft.keyMost), () -> {
            int next = 0;
            for (int i = 0; i < MOST.length; i++) if (MOST[i] == s.craft.keyMost) next = (i + 1) % MOST.length;
            s.craft.keyMost = MOST[next];
        }).usable(() -> !KeyForge.running()));
        prices.clear();
        for (int i = 0; s.craft.keySell && i < rows && i + scroll < shown.size(); i++) {
            KeyForge.Recipe recipe = shown.get(i + scroll);
            if (recipe.locked()) continue;
            EditBox box = Market.input(x + w - 14 - PRICE, listY + i * ROW + 3, PRICE, L.t("Price"), L.t("Price"), 12);
            Long price = s.craft.keyPrices.get(recipe.id());
            if (price != null) box.setValue("" + price);
            box.setResponder(text -> {
                long read = SellLogic.parsePrice(text);
                if (read > 0) s.craft.keyPrices.put(recipe.id(), read);
                else s.craft.keyPrices.remove(recipe.id());
            });
            prices.add(addRenderableWidget(box));
        }
        int foot = y + h - FOOT + 4;
        addRenderableWidget(new Market.Button(x + w - 8 - 16, y + 3, 16, 16, () -> L.t("Close"), this::onClose).cross());
        addRenderableWidget(new Market.Button(x + 8, foot, 54, 16, () -> L.t("Back"), () -> open(ToolsScreen.back())));
        addRenderableWidget(new Market.Button(x + w - 8 - 110, foot, 110, 16,
                () -> KeyForge.running() ? L.t("Stop") : L.t("Make the keys"), () -> {
            if (KeyForge.running()) KeyForge.stop(L.t("Stopped"));
            else KeyForge.start();
        }).look(Market.Look.GOLD).usable(() -> KeyForge.running() || !shown.isEmpty()));
    }

    @Override
    public void tick() {
        super.tick();
        // The answer to /keyforge has just arrived; a price being written is not interrupted.
        if (shown != KeyForge.recipes() && !KeyForge.running() && !(getFocused() instanceof EditBox)) rebuildWidgets();
    }

    private int rowAt(double mx, double my) {
        if (mx < x + 8 || mx >= x + w - 14 - (Settings.get().craft.keySell ? PRICE + 4 : 0) || my < listY) return -1;
        int row = (int) (my - listY) / ROW;
        return row < rows && row + scroll < shown.size() ? row + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        int row = button == 0 && !KeyForge.running() ? rowAt(mx, my) : -1;
        if (row < 0 || shown.get(row).locked()) return false;
        List<String> chosen = Settings.get().craft.keyForge;
        String id = shown.get(row).id();
        if (!chosen.remove(id)) chosen.add(id);
        Sfx.click();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int next = Math.max(0, Math.min(scroll - (int) Math.signum(dy), shown.size() - rows));
        if (next != scroll) {
            scroll = next;
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void removed() {
        Settings.get().save();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, Theme.veil(0x78000000));
        Market.frame(g, x, y, w, h, "Keycraft");
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        if (shown.isEmpty()) Market.center(g, KeyForge.waiting() ? L.t("Waiting for the server") : L.t("/keyforge does not answer here"),
                x + w / 2, listY + 20, w - 20, Market.DIM);
        int over = rowAt(mouseX, mouseY);
        List<String> chosen = Settings.get().craft.keyForge;
        for (int i = 0; i < rows && i + scroll < shown.size(); i++) {
            KeyForge.Recipe recipe = shown.get(i + scroll);
            int top = listY + i * ROW, right = x + w - 14 - (Settings.get().craft.keySell ? PRICE + 4 : 0);
            boolean on = chosen.contains(recipe.id()) && !recipe.locked();
            Market.box(g, x + 8, top, right - x - 8, ROW - 2,
                    on ? Market.GOLD_DARK : i + scroll == over && !recipe.locked() ? Market.HOVER : Market.CARD,
                    on ? Market.GOLD : Market.LINE);
            g.renderItem(recipe.icon(), x + 11, top + 2);
            Market.draw(g, recipe.name(), x + 31, top + 6, recipe.locked() ? Market.DIM : Market.TEXT);
            int from = x + 31 + Ui.width(recipe.name()) + 8;
            if (recipe.locked()) Market.draw(g, recipe.why(), from, top + 6, Market.DIM);
            else for (int j = 0; j < recipe.needs().size() && from + 40 < right; j++) {
                ForgeLogic.Need need = recipe.needs().get(j);
                g.renderItem(Ui.icon(need.item()), from, top + 2);
                Market.draw(g, "" + need.count(), from + 18, top + 6, Market.SOFT);
                from += 24 + Ui.width("" + need.count());
            }
        }
        Ui.scrollbar(g, x + w - 11, listY, rows * ROW, scroll * ROW, (shown.size() - rows) * ROW);
        for (EditBox box : prices) Market.field(g, box);
        String text = KeyForge.status().isEmpty() ? L.t("Stand near your chests, choose the keys, then start.") : KeyForge.status();
        Market.center(g, text, x + w / 2, y + h - FOOT - 12, w - 20, Market.SOFT);
    }
}
