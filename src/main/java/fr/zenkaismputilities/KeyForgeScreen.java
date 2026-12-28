package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;

import java.util.ArrayList;
import java.util.List;

/** Keycraft : les clés de /keyforge à cocher, leur prix, et le départ. Ce menu reste ouvert pendant le travail. */
public final class KeyForgeScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, ROW = 22, PRICE = 62;
    private static final int[] MOST = {0, 1, 5, 10, 25, 50, 100};
    private int x, y, w, h, listY, rows, scroll;
    private List<KeyForge.Recipe> shown = List.of();
    private final List<EditBox> prices = new ArrayList<>();

    public KeyForgeScreen() {
        super(Ui.text("Keycraft").getString());
        // Les recettes et les verrous changent avec le niveau : demandés à chaque ouverture.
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
        addRenderableWidget(new Market.Button(x + 8, by, bw, 16, () -> L.t("Sell them", "Les vendre"), () -> {
            s.keySell = !s.keySell;
            rebuildWidgets();
        }).lit(() -> s.keySell).check().usable(() -> !KeyForge.running()).tip(L.t(
                "When the keys are made, each one goes to /ah alone, at the price written on its line. It stops if the market is full.",
                "Une fois les clés faites, chacune part à l'AH toute seule, au prix écrit sur sa ligne. Ça s'arrête si le marché est plein.")));
        addRenderableWidget(new Market.Button(x + 8 + bw + 4, by, bw, 16, () -> L.t("Only my chests", "Mes coffres seulement"), () -> s.keyMine = !s.keyMine)
                .lit(() -> s.keyMine).check().usable(() -> !KeyForge.running()).tip(L.t(
                        "ON: only the chests counted in your workshop. OFF: every chest, barrel and shulker box you can reach and see from here.",
                        "OUI : seulement les coffres comptés dans ton atelier. NON : tous les coffres, tonneaux et shulkers que tu peux toucher et voir d'ici.")));
        addRenderableWidget(new Market.Button(x + 8 + 2 * (bw + 4), by, bw, 16,
                () -> L.t("Keys", "Clés") + " : " + (s.keyMost == 0 ? L.t("As many as possible", "Autant que possible") : "" + s.keyMost), () -> {
            int next = 0;
            for (int i = 0; i < MOST.length; i++) if (MOST[i] == s.keyMost) next = (i + 1) % MOST.length;
            s.keyMost = MOST[next];
        }).usable(() -> !KeyForge.running()));
        prices.clear();
        for (int i = 0; s.keySell && i < rows && i + scroll < shown.size(); i++) {
            KeyForge.Recipe recipe = shown.get(i + scroll);
            if (recipe.locked()) continue;
            EditBox box = Market.input(x + w - 14 - PRICE, listY + i * ROW + 3, PRICE, L.t("Price", "Prix"), L.t("Price", "Prix"), 12);
            Long price = s.keyPrices.get(recipe.id());
            if (price != null) box.setValue("" + price);
            box.setResponder(text -> {
                long read = SellLogic.parsePrice(text);
                if (read > 0) s.keyPrices.put(recipe.id(), read);
                else s.keyPrices.remove(recipe.id());
            });
            prices.add(addRenderableWidget(box));
        }
        int foot = y + h - FOOT + 4;
        addRenderableWidget(new Market.Button(x + w - 8 - 16, y + 3, 16, 16, () -> L.t("Close", "Fermer"), this::onClose).cross());
        addRenderableWidget(new Market.Button(x + 8, foot, 54, 16, () -> L.t("Back", "Retour"), () -> open(new ToolsScreen())));
        addRenderableWidget(new Market.Button(x + w - 8 - 110, foot, 110, 16, () -> KeyForge.running() ? L.t("Stop", "Arrêter") : L.t("Make the keys", "Fabriquer"), () -> {
            if (KeyForge.running()) KeyForge.stop(L.t("Stopped", "Arrêté"));
            else KeyForge.start();
        }).look(Market.Look.GOLD).usable(() -> KeyForge.running() || !shown.isEmpty()));
    }

    @Override
    public void tick() {
        super.tick();
        // La réponse de /keyforge vient d'arriver ; un prix en cours d'écriture n'est pas interrompu.
        if (shown != KeyForge.recipes() && !KeyForge.running() && !(getFocused() instanceof EditBox)) rebuildWidgets();
    }

    private int rowAt(double mx, double my) {
        if (mx < x + 8 || mx >= x + w - 14 - (Settings.get().keySell ? PRICE + 4 : 0) || my < listY) return -1;
        int row = (int) (my - listY) / ROW;
        return row < rows && row + scroll < shown.size() ? row + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        int row = button == 0 && !KeyForge.running() ? rowAt(mx, my) : -1;
        if (row < 0 || shown.get(row).locked()) return false;
        List<String> chosen = Settings.get().keyForge;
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
        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, "Keycraft");
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        if (shown.isEmpty()) Market.center(g, KeyForge.waiting() ? L.t("Waiting for the server", "En attente du serveur") : L.t("/keyforge does not answer here", "/keyforge ne répond pas ici"),
                x + w / 2, listY + 20, w - 20, Market.DIM);
        int over = rowAt(mouseX, mouseY);
        List<String> chosen = Settings.get().keyForge;
        for (int i = 0; i < rows && i + scroll < shown.size(); i++) {
            KeyForge.Recipe recipe = shown.get(i + scroll);
            int top = listY + i * ROW, right = x + w - 14 - (Settings.get().keySell ? PRICE + 4 : 0);
            boolean on = chosen.contains(recipe.id()) && !recipe.locked();
            Market.box(g, x + 8, top, right - x - 8, ROW - 2, on ? Market.GOLD_DARK : i + scroll == over && !recipe.locked() ? Market.HOVER : Market.CARD, on ? Market.GOLD : Market.LINE);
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
        String text = KeyForge.status().isEmpty() ? L.t("Stand near your chests, choose the keys, then start.", "Mets-toi près de tes coffres, choisis les clés, puis lance.") : KeyForge.status();
        Market.center(g, text, x + w / 2, y + h - FOOT - 12, w - 20, Market.SOFT);
    }
}
