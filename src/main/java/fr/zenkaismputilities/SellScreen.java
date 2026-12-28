package fr.zenkaismputilities;

import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

/**
 * Vente, présentée comme le marché du serveur : une carte par objet consigné, ses options à droite
 * quand on la choisit, et une page pour consigner un objet de l'inventaire. Vendre reste le travail
 * de SellEngine.
 */
public final class SellScreen extends SellView {
    private static final int[] LOTS = {1, 8, 16, 32, 64};

    private boolean dragging;
    /** Vrai si l'écran vient de l'hôtel des ventes : Retour y ramène. */
    private final boolean fromMarket;

    public SellScreen() {
        this(false);
    }

    SellScreen(boolean fromMarket) {
        this.fromMarket = fromMarket;
    }

    private Market.Button button(int bx, int by, int bw, int bh, Supplier<String> label,
                                 Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, bh, label, () -> {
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
        wasRunning = SellEngine.running();
        if (wasRunning) adding = false;
        if (!SellRules.get().contains(selected)) selected = null;
        searchBox = priceBox = null;
        confirmForget = false;
        if (adding) initAdd();
        else initList();
        initFooter();
        refresh();
        scroll = target;
    }

    private void initList() {
        int top = y + HEAD + 4;
        gridX = x + 8;
        gridW = w - 16 - (selected == null ? 0 : SIDE + 6);
        gridY = top + 38;
        gridH = y + h - FOOT - 4 - gridY;
        columns = Math.max(1, Math.min(6, (gridW - 8 + GAP) / (68 + GAP)));
        cardW = (gridW - 8 - (columns - 1) * GAP) / columns;

        Settings s = Settings.get();
        String[] names = {L.t("Recent", "Récents"), L.t("Name", "Nom"), L.t("Price", "Prix"),
                L.t("Unit price", "Prix/unité"), L.t("Stock", "Stock")};
        String[] tips = {L.t("Last saved first.", "Derniers consignés d'abord."),
                L.t("Alphabetical order.", "Ordre alphabétique."),
                L.t("Price of one lot.", "Prix d'un lot."),
                L.t("Price of one item, whatever the lot size.", "Prix d'un seul objet, quelle que soit la taille du lot."),
                L.t("Number of lots you can sell now.", "Nombre de lots vendables maintenant.")};
        int stockW = Math.min(74, gridW / 4), free = gridW - stockW - 6, chipX = gridX;
        for (String name : names) free -= Ui.width(name + " ↓");
        for (int i = 0; i < names.length; i++) {
            int mode = i;
            // Chaque onglet suit la longueur de son nom : tous restent lisibles avec la colonne ouverte.
            int chip = Math.max(12, Ui.width(names[i] + " ↓") + free / names.length);
            button(chipX, top, chip, 16, () -> s.sellSort != mode ? names[mode]
                    : names[mode] + (SellSort.ascending(mode, s.sellReversed) ? " ↑" : " ↓"), () -> {
                // Un second clic sur le même tri inverse l'ordre.
                s.sellReversed = s.sellSort == mode && !s.sellReversed;
                s.sellSort = mode;
                target = 0;
            }).lit(() -> s.sellSort == mode).tip(tips[i] + " "
                    + L.t("Click again to reverse.", "Reclique pour inverser."));
            chipX += chip;
        }
        button(gridX + gridW - stockW, top, stockW, 16, () -> L.t("In stock", "En stock"), () -> {
            s.sellStockOnly = !s.sellStockOnly;
            target = 0;
        }).check().lit(() -> s.sellStockOnly).tip(L.t("Only what you have in your inventory.",
                "Seulement ce que tu as dans ton inventaire."));

        int addW = Math.min(110, gridW / 2);
        searchBox = Market.input(gridX, top + 19, gridW - addW - 4, L.t("Search", "Recherche"),
                L.t("Search by name...", "Chercher un nom..."), 40);
        searchBox.setValue(search);
        searchBox.setResponder(v -> {
            search = v;
            target = 0;
            sort();
        });
        addRenderableWidget(searchBox);
        button(gridX + gridW - addW, top + 19, addW, 16, () -> L.t("+ Add an item", "+ Ajouter un objet"),
                () -> page(true)).look(Market.Look.GOLD).usable(SellScreen::idle)
                .tip(L.t("Pick an item from your inventory and set its price.",
                        "Choisis un objet de ton inventaire et fixe son prix."));
        if (selected != null) initSide(x + w - 8 - SIDE, top);
    }

    private void initSide(int sx, int top) {
        SellRules.Rule r = selected;
        int bx = sx + 6, bw = SIDE - 12, by = top + (tall() ? 74 : 32);
        priceBox = Market.input(bx, by, bw - 34, L.t("Price", "Prix"), L.t("Price: 8M, 500k", "Prix : 8M, 500k"), 24);
        priceBox.setValue(newPrice);
        priceBox.setResponder(v -> newPrice = v);
        addRenderableWidget(priceBox);
        button(bx + bw - 30, by, 30, 16, () -> "OK", this::changePrice).usable(SellScreen::idle)
                .lit(() -> SellLogic.parsePrice(newPrice) != r.price)
                .tip(L.t("Save the new price of one lot.", "Enregistrer le nouveau prix d'un lot."));

        int count = by + 33;
        String[] labels = {"0", "-1", "+1", "5", "10", L.t("All", "Tout")};
        int bit = (bw - 5 * 2) / 6;
        for (int i = 0; i < labels.length; i++) {
            int which = i;
            button(bx + i * (bit + 2), count, bit, 16, () -> labels[which], () -> choose(r, switch (which) {
                case 0 -> 0;
                case 1 -> r.chosen - 1;
                case 2 -> r.chosen + 1;
                case 3 -> 5;
                case 4 -> 10;
                default -> Integer.MAX_VALUE;
            })).usable(SellScreen::idle).tip(L.t("Number of lots to sell.", "Nombre de lots à vendre."));
        }
        button(bx, count + 19, bw, 16, () -> r.useLore ? L.t("Description: identical", "Description : identique")
                : L.t("Description: ignored", "Description : ignorée"), () -> {
            r.useLore = !r.useLore;
            SellRules.store();
        }).usable(SellScreen::idle).tip(L.t(
                "Identical: only items with the same description are sold. Ignored: name, look and enchantments are enough.",
                "Identique : seuls les objets avec la même description sont vendus. Ignorée : nom, apparence et enchantements suffisent."));
        button(bx, count + 38, bw, 16, () -> confirmForget ? L.t("Click again to confirm", "Reclique pour confirmer")
                : L.t("Forget this item", "Oublier cet objet"), () -> {
            if (confirmForget) {
                SellRules.get().remove(r);
                SellRules.store();
                select(null);
            } else {
                confirmForget = true;
            }
        }).usable(SellScreen::idle).tip(L.t("Removes it from this list. Your items are not touched.",
                "Le retire de cette liste. Tes objets ne bougent pas."));
    }

    private void initAdd() {
        int top = y + HEAD + 4;
        slotsX = x + 10;
        slotsY = top + 14;
        formX = slotsX + 9 * SLOT + 10;
        formW = x + w - 10 - formX;
        if (picked < 0 && minecraft.player != null && !minecraft.player.getMainHandItem().isEmpty()) {
            picked = minecraft.player.getInventory().selected;
        }
        int by = top + 48, bit = (formW - 2 * 2) / 3;
        for (int i = 0; i <= LOTS.length; i++) {
            int size = i < LOTS.length ? LOTS[i] : 0;
            button(formX + i % 3 * (bit + 2), by + i / 3 * 18, bit, 16, () -> size > 0 ? "x" + size
                    : L.t("Stack: %s", "Pile : %s").formatted(inventory(picked).getCount()),
                    () -> lot = size > 0 ? size : Math.max(1, inventory(picked).getCount()))
                    .lit(() -> size > 0 && lot == size)
                    .usable(() -> size == 0 ? !inventory(picked).isEmpty()
                            : inventory(picked).isEmpty() || size <= inventory(picked).getMaxStackSize())
                    .tip(size > 0 ? L.t("Items per sale.", "Nombre d'objets par mise en vente.")
                            : L.t("Lot size = the quantity of this stack.", "Lot = la quantité de cette pile."));
        }
        priceBox = Market.input(formX, by + 50, formW, L.t("Price", "Prix"), L.t("Price: 8M, 500k", "Prix : 8M, 500k"), 24);
        priceBox.setValue(price);
        priceBox.setResponder(v -> price = v);
        addRenderableWidget(priceBox);
    }

    private void initFooter() {
        button(x + w - 8 - 16, y + 3, 16, 16, () -> L.t("Close", "Fermer"), this::onClose).cross();
        if (!adding) {
            button(x + w - 30 - 2 * (ListingScreen.TAB + 2), y + 3, ListingScreen.TAB, 16, () -> L.t("Sell", "Vente"), () -> { })
                    .icon("minecraft:gold_ingot").lit(() -> true);
            button(x + w - 30 - (ListingScreen.TAB + 2), y + 3, ListingScreen.TAB, 16, () -> L.t("Listings", "Annonces"), () -> open(new ListingScreen(fromMarket)))
                    .icon("minecraft:bell").tip(L.t("Choose which listings show in the chat, and get a sound at your price.",
                            "Choisis quelles mises en vente s'affichent dans le chat, et reçois un son à ton prix."));
        }
        int by = y + h - FOOT + 4, bw = Math.min(118, (w - 16 - 54 - 8) / 2), bx = x + w - 8;
        if (adding) {
            button(bx - bw, by, bw, 16, () -> L.t("Save item", "Consigner"), this::save).look(Market.Look.GOLD)
                    .tip(L.t("The price is for one lot. Nothing is sold yet.",
                            "Le prix est celui d'un lot. Rien n'est encore vendu."));
            button(bx - bw - 58, by, 54, 16, () -> L.t("Back", "Retour"), () -> page(false));
            return;
        }
        if (wasRunning) {
            button(bx - 2 * bw - 4, by, 2 * bw + 4, 16, () -> L.t("STOP", "ARRÊTER"),
                    () -> SellEngine.stop(L.t("Stopped", "Arrêté"))).look(Market.Look.RED);
        } else {
            button(bx - bw, by, bw, 16, () -> L.t("Sell chosen (%s)", "Vendre choisis (%s)").formatted(chosenLots),
                    () -> SellEngine.start(SellEngine.plan(false))).look(Market.Look.GOLD)
                    .usable(() -> chosenLots > 0).tip(L.t("Sells the lots chosen with - and +.",
                            "Vend les lots choisis avec - et +."));
            button(bx - 2 * bw - 4, by, bw, 16, () -> confirmAll
                    ? L.t("Confirm %s lots", "Confirmer %s lots").formatted(allLots)
                    : L.t("Sell ALL (%s)", "TOUT vendre (%s)").formatted(allLots), () -> {
                if (confirmAll) SellEngine.start(SellEngine.plan(true));
                confirmAll = !confirmAll && allLots > 0;
            }).lit(() -> confirmAll).usable(() -> allLots > 0).tip(L.t(
                    "Sells every saved item you have. Asks for a second click.",
                    "Vend tout ce que tu as de consigné. Demande un second clic."));
        }
        countRight = bx - 2 * bw - 68;
        button(bx - 2 * bw - 62, by, 54, 16, () -> L.t("Back", "Retour"), this::back);
    }

    private void back() {
        if (!fromMarket || minecraft.player == null) {
            open(new ToolsScreen());
            return;
        }
        // C'est le serveur qui ouvre son marché, avec les ventes à jour.
        onClose();
        minecraft.player.connection.sendCommand("ah");
    }

    @Override
    public void tick() {
        refresh();
        // Les boutons du bas changent quand une vente commence ou finit.
        if (SellEngine.running() != wasRunning) rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && adding) {
            page(false);
            return true;
        }
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && priceBox != null
                && getFocused() == priceBox) {
            if (adding) save();
            else changePrice();
            refresh();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean overScrollbar(double mx, double my) {
        return !adding && maxScroll() > 0 && mx >= gridX + gridW - 7 && mx < gridX + gridW + 2
                && my >= gridY && my < gridY + gridH;
    }

    private void dragTo(double my) {
        int thumb = Math.max(12, gridH * gridH / (gridH + maxScroll()));
        double part = (my - gridY - thumb / 2.0) / Math.max(1, gridH - thumb);
        target = scroll = (float) (Math.max(0, Math.min(1, part)) * maxScroll());
    }

    private void click() {
        Sfx.click();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            // Après un bouton (ouvrir la page, taille du lot), le prix peut être tapé tout de suite.
            if (adding && !inventory(picked).isEmpty()) setFocused(priceBox);
            return true;
        }
        setFocused(null);
        if (button != 0) return false;
        int slot = slotAt(mx, my);
        if (slot >= 0) {
            ItemStack stack = inventory(slot);
            if (stack.isEmpty()) return true;
            picked = slot;
            message = "";
            if (lot > stack.getMaxStackSize()) lot = 1;
            click();
            // Le prix peut être tapé tout de suite.
            setFocused(priceBox);
            return true;
        }
        if (overScrollbar(mx, my)) {
            dragging = true;
            dragTo(my);
            return true;
        }
        int i = cardAt(mx, my);
        if (i < 0) return false;
        SellRules.Rule rule = rule(items.get(i));
        int step = stepAt(i, mx, my);
        click();
        if (step == 0) {
            select(rule == selected ? null : rule);
        } else {
            choose(rule, hasShiftDown() ? (step < 0 ? 0 : Integer.MAX_VALUE) : rule.chosen + step);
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
}
