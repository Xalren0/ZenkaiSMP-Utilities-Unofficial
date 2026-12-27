package fr.zenkaismputilities;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Vente, présentée comme le marché du serveur : une carte par objet consigné, ses options à droite
 * quand on la choisit, et une page pour consigner un objet de l'inventaire. Vendre reste le travail
 * de SellEngine.
 */
public final class SellScreen extends ZScreen {
    private static final int[] LOTS = {1, 8, 16, 32, 64};
    private static final int HEAD = 20, FOOT = 24, CARD_H = 70, GAP = 5, SIDE = 146, SLOT = 18;

    private static String price = "", search = "";
    private static int lot = 1;

    /** Toutes les consignes, puis celles à montrer dans l'ordre choisi. */
    private List<SellSort.Item> all = new ArrayList<>(), items = new ArrayList<>();
    private SellRules.Rule selected;
    /** Page "Ajouter un objet", et la case de l'inventaire choisie (-1 : aucune). */
    private boolean adding;
    private int picked = -1;
    private final boolean[] known = new boolean[36];
    private String message = "", seen = "", newPrice = "";
    private boolean good, confirmAll, confirmForget, wasRunning;
    private int chosenLots, allLots;
    private long chosenSum, allSum;

    private int x, y, w, h, gridX, gridY, gridW, gridH, columns, cardW, countRight, slotsX, slotsY, formX, formW;
    private float scroll, target;
    private boolean dragging;
    private long last = System.nanoTime();
    private EditBox searchBox, priceBox;

    private SellRules.Rule hovered;
    private List<Component> tooltip = List.of();

    /** Vrai si l'écran vient de l'hôtel des ventes : Retour y ramène. */
    private final boolean fromMarket;

    public SellScreen() {
        this(false);
    }

    SellScreen(boolean fromMarket) {
        super(L.t("Sell", "Vente"));
        this.fromMarket = fromMarket;
    }

    // ------------------------------------------------------------------ données

    private static SellRules.Rule rule(SellSort.Item item) {
        return SellRules.get().get(item.index());
    }

    private ItemStack inventory(int slot) {
        return minecraft.player == null || slot < 0 ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(slot);
    }

    private static long sum(List<SellRules.Rule> plan) {
        long total = 0;
        for (SellRules.Rule r : plan) total += r.price;
        return total;
    }

    /** Relit les stocks. Appelé à chaque tick et après chaque action, jamais à chaque image. */
    private void refresh() {
        List<SellRules.Rule> rules = SellRules.get();
        List<SellSort.Item> fresh = new ArrayList<>();
        StringBuilder state = new StringBuilder();
        for (int i = 0; i < rules.size(); i++) {
            SellRules.Rule r = rules.get(i);
            int available = SellEngine.available(r);
            // Pendant la vente, c'est SellEngine qui décompte les lots choisis.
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
        // Un changement d'inventaire annule la confirmation en attente.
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

    private void sort() {
        Settings s = Settings.get();
        items = SellSort.view(all, search, s.sellStockOnly, s.sellSort, s.sellReversed);
        target = Math.max(0, Math.min(target, maxScroll()));
    }

    private void say(boolean good, String text) {
        this.good = good;
        message = text;
    }

    // ------------------------------------------------------------------ boutons

    private Market.Button button(int bx, int by, int bw, int bh, Supplier<String> label,
                                 Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, bh, label, () -> {
            action.run();
            refresh();
        }));
    }

    /** Modifie une consigne : impossible pendant une vente. */
    private static boolean idle() {
        return !SellEngine.running();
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

    /** Vrai si la colonne de droite a la place d'une grande icône. */
    private boolean tall() {
        return h - HEAD - FOOT - 8 >= 166;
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

    // ------------------------------------------------------------------ actions

    private void back() {
        if (!fromMarket || minecraft.player == null) {
            open(new ToolsScreen());
            return;
        }
        // C'est le serveur qui ouvre son marché, avec les ventes à jour.
        onClose();
        minecraft.player.connection.sendCommand("ah");
    }

    private void page(boolean add) {
        adding = add;
        picked = -1;
        message = "";
        rebuildWidgets();
    }

    private void select(SellRules.Rule rule) {
        selected = rule;
        newPrice = rule == null ? "" : SellLogic.format(rule.price);
        message = "";
        rebuildWidgets();
    }

    private static void choose(SellRules.Rule rule, int lots) {
        if (idle()) rule.chosen = Math.max(0, Math.min(lots, SellEngine.available(rule)));
    }

    private void changePrice() {
        long value = SellLogic.parsePrice(newPrice);
        if (selected == null || !idle()) return;
        if (value < 0) {
            say(false, L.t("Invalid price", "Prix invalide"));
            return;
        }
        selected.price = value;
        SellRules.store();
        priceBox.setValue(SellLogic.format(value));
        say(true, L.t("New price: %s $", "Nouveau prix : %s $").formatted(SellLogic.format(value)));
    }

    private void save() {
        ItemStack stack = inventory(picked);
        long value = SellLogic.parsePrice(price);
        if (!idle()) return;
        if (stack.isEmpty()) say(false, L.t("Pick an item first", "Choisis d'abord un objet"));
        else if (value < 0) say(false, L.t("Invalid price", "Prix invalide"));
        else if (!SellRules.define(stack.copy(), lot, value)) {
            say(false, L.t("This item cannot stack that high", "Cet objet ne s'empile pas autant"));
        } else {
            say(true, L.t("Saved: lot of %s = %s $", "Consigné : lot de %s = %s $")
                    .formatted(lot, SellLogic.format(value)));
            priceBox.setValue("");
        }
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

    // ------------------------------------------------------------------ souris

    private int maxScroll() {
        if (adding || columns < 1) return 0;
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
        if (adding || mx < gridX || my < gridY || my >= gridY + gridH) return -1;
        int column = (int) (mx - gridX) / (cardW + GAP), row = (int) (my - gridY + scroll) / (CARD_H + GAP);
        int i = row * columns + column;
        if (column >= columns || i >= items.size()) return -1;
        return mx < cardX(i) + cardW && my < cardY(i) + CARD_H ? i : -1;
    }

    /** -1 sur le bouton -, 1 sur le bouton +, 0 ailleurs sur la carte. */
    private int stepAt(int i, double mx, double my) {
        if (items.get(i).available() < 1 || my < cardY(i) + CARD_H - 17) return 0;
        return mx < cardX(i) + 18 ? -1 : mx >= cardX(i) + cardW - 18 ? 1 : 0;
    }

    private int slotX(int slot) {
        return slotsX + slot % 9 * SLOT;
    }

    /** Comme dans l'inventaire : la barre 1-9 est en bas, un peu à part. */
    private int slotY(int slot) {
        return slot < 9 ? slotsY + 3 * SLOT + 4 : slotsY + (slot / 9 - 1) * SLOT;
    }

    private int slotAt(double mx, double my) {
        for (int i = 0; adding && i < 36; i++) {
            if (mx >= slotX(i) && mx < slotX(i) + SLOT && my >= slotY(i) && my < slotY(i) + SLOT) return i;
        }
        return -1;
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

    // ------------------------------------------------------------------ dessin

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        // Infobulle de l'objet, par-dessus tout le reste ; relue seulement quand l'objet change.
        int i = cardAt(mouseX, mouseY), slot = slotAt(mouseX, mouseY);
        if (i >= 0 && stepAt(i, mouseX, mouseY) == 0) {
            SellRules.Rule rule = rule(items.get(i));
            if (rule != hovered) {
                hovered = rule;
                tooltip = rule.stack().isEmpty() ? List.of()
                        : rule.stack().getTooltipLines(minecraft.player, TooltipFlag.Default.NORMAL);
            }
            if (!tooltip.isEmpty()) g.renderComponentTooltip(Ui.font(), tooltip, mouseX, mouseY);
        } else if (slot >= 0 && !inventory(slot).isEmpty()) {
            g.renderTooltip(Ui.font(), inventory(slot), mouseX, mouseY);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        scroll += (target - scroll) * Math.min(1f, dt * 18f);
        if (Math.abs(target - scroll) < 0.5f) scroll = target;

        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, L.t("Sell", "Vente"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        header(g);
        if (adding) addPage(g, mouseX, mouseY);
        else list(g, mouseX, mouseY);
    }

    private void header(GuiGraphics g) {
        String status = SellEngine.status(), text = message;
        int color = good ? Market.GREEN : Market.RED;
        if (SellEngine.running() || text.isEmpty() && !status.isEmpty()) {
            text = status;
            color = Market.GOLD;
        }
        if (text.isEmpty()) {
            text = adding ? L.t("Add an item", "Ajouter un objet") : L.t("My saved items", "Mes objets consignés");
            color = Market.SOFT;
        }
        String total = SellLogic.format(chosenSum) + " $";
        int right = x + w - 30 - (adding ? 0 : 2 * (ListingScreen.TAB + 2)), totalW = adding || chosenSum == 0 ? 0 : Ui.width(total) + 8, room = right - x - 10 - totalW;
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, color);
        if (totalW > 0) Market.draw(g, total, right + 8 - totalW, y + 8, Market.GOLD);
    }

    private void list(GuiGraphics g, int mouseX, int mouseY) {
        int countRoom = countRight - x - 10;
        String count = L.t("Items: %s", "Objets : %s").formatted(items.size());
        int countW = Math.min(countRoom, Ui.width(count));
        if (countRoom > 30) Market.center(g, count, x + 10 + countW / 2, y + h - FOOT + 8, countRoom, Market.DIM);
        Market.field(g, searchBox);
        if (items.isEmpty()) {
            boolean none = all.isEmpty();
            int cx = gridX + gridW / 2, cy = gridY + gridH / 2;
            Market.center(g, none ? L.t("Nothing saved yet", "Rien de consigné pour l'instant")
                    : L.t("No item found", "Aucun objet trouvé"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, none ? L.t("Click + Add an item to start.", "Clique + Ajouter un objet pour commencer.")
                    : L.t("Try another search or filter.", "Essaie une autre recherche ou un autre filtre."),
                    cx, cy + 4, gridW - 10, Market.DIM);
        } else {
            int hover = cardAt(mouseX, mouseY);
            g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
            for (int i = 0; i < items.size(); i++) {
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
        if (selected != null) side(g, x + w - 8 - SIDE, y + HEAD + 4);
    }

    private void card(GuiGraphics g, int i, int cx, int cy, boolean hover, int mouseX, int mouseY) {
        SellSort.Item item = items.get(i);
        SellRules.Rule rule = rule(item);
        boolean stocked = item.available() > 0, on = rule == selected;
        int fill = on ? Market.PICKED : hover ? Market.HOVER : Market.CARD;
        // Pas de bordure au repos, comme au marché : elle signale la carte ouverte, survolée ou choisie.
        Market.box(g, cx, cy, cardW, CARD_H, fill,
                on ? Market.GOLD : hover ? Market.DIM : rule.chosen > 0 ? Market.GOLD_DARK : fill);
        int middle = cx + cardW / 2;
        g.renderItem(rule.stack(), middle - 8, cy + 4);
        if (rule.lot > 1) g.renderItemDecorations(Ui.font(), rule.stack(), middle - 8, cy + 4, "" + rule.lot);
        name(g, rule.stack(), middle, cy + 23, cardW - 6, 1f);
        g.fill(cx + 3, cy + 34, cx + cardW - 3, cy + 35, Market.LINE);
        Market.center(g, SellSort.brief(rule.price) + " $", middle, cy + 39, cardW - 6, Market.GOLD);
        if (!stocked) {
            // Voile sombre : consigné, mais rien à vendre pour l'instant.
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(cx + 1, cy + 1, cx + cardW - 1, cy + 48, 0x90000000 | Market.PANEL & 0xFFFFFF);
            g.pose().popPose();
            Market.center(g, L.t("Out of stock", "Pas en stock"), middle, cy + 55, cardW - 6, Market.DIM);
            return;
        }
        int step = hover ? stepAt(i, mouseX, mouseY) : 0;
        step(g, "-", cx + 3, cy + CARD_H - 17, step < 0, rule.chosen > 0);
        step(g, "+", cx + cardW - 17, cy + CARD_H - 17, step > 0, rule.chosen < item.available());
        Market.center(g, rule.chosen + "/" + item.available(), middle, cy + CARD_H - 14, cardW - 38,
                rule.chosen > 0 ? Market.TEXT : Market.DIM);
    }

    private static void step(GuiGraphics g, String sign, int bx, int by, boolean hover, boolean usable) {
        boolean lit = usable && hover && idle();
        Market.box(g, bx, by, 14, 14, lit ? Market.GOLD : Market.PANEL, lit ? Market.GOLD_DARK : Market.LINE);
        Market.center(g, sign, bx + 7, by + 3, 14, usable && idle() ? Market.TEXT : 0xFF6E6658);
    }

    /** Nom de l'objet avec ses couleurs, dans la police du serveur : réduit jusqu'à "smallest", puis coupé par "..". */
    private static void name(GuiGraphics g, ItemStack stack, int cx, int cy, int room, float smallest) {
        Component name = stack.getHoverName();
        int full = Math.max(1, Ui.font().width(name));
        float scale = Math.max(smallest, Math.min(1f, room / (float) full));
        int most = (int) (room / scale);
        FormattedText shown = name;
        if (full > most) {
            FormattedText start = Ui.font().substrByWidth(name, most - Ui.font().width(".."));
            Style[] end = {Style.EMPTY};
            start.visit((style, part) -> {
                end[0] = style;
                return Optional.empty();
            }, Style.EMPTY);
            shown = FormattedText.composite(start, FormattedText.of("..", end[0]));
        }
        g.pose().pushPose();
        g.pose().translate(cx, cy + 4, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(Ui.font(), Language.getInstance().getVisualOrder(shown), -Ui.font().width(shown) / 2, -4, Market.TEXT, true);
        g.pose().popPose();
    }

    private void side(GuiGraphics g, int sx, int top) {
        SellRules.Rule r = selected;
        int sh = y + h - FOOT - 4 - top, middle = sx + SIDE / 2, bx = sx + 6, bw = SIDE - 12;
        Market.box(g, sx, top, SIDE, sh, Market.PANEL, Market.LINE);
        g.fill(sx + 1, top, sx + SIDE - 1, top + 2, Market.GOLD);
        int line;
        if (tall()) {
            g.pose().pushPose();
            g.pose().translate(middle - 16, top + 6, 0);
            g.pose().scale(2f, 2f, 1f);
            g.renderItem(r.stack(), 0, 0);
            g.pose().popPose();
            name(g, r.stack(), middle, top + 41, bw, 0.7f);
            Market.pair(g, L.t("Lot of %s", "Lot de %s").formatted(r.lot), SellLogic.format(r.price) + " $", bx, top + 52, bw, Market.GOLD);
            Market.pair(g, L.t("Each", "L'unité"), unit(r), bx, top + 63, bw, Market.SOFT);
            line = top + 74;
        } else {
            g.renderItem(r.stack(), bx, top + 3);
            name(g, r.stack(), bx + 19 + (bw - 19) / 2, top + 7, bw - 19, 0.7f);
            Market.pair(g, L.t("Lot of %s", "Lot de %s").formatted(r.lot), SellLogic.format(r.price) + " $", bx, top + 21, bw, Market.GOLD);
            line = top + 32;
        }
        Market.field(g, priceBox);
        Market.pair(g, L.t("Lots to sell", "Lots à vendre"), r.chosen + " / " + available(r), bx, line + 21, bw,
                r.chosen > 0 ? Market.TEXT : Market.DIM);
    }

    private int available(SellRules.Rule rule) {
        for (SellSort.Item item : all) if (rule(item) == rule) return item.available();
        return 0;
    }

    /** Prix d'un seul objet, avec "~" s'il ne tombe pas juste. */
    private static String unit(SellRules.Rule r) {
        return (r.price % r.lot == 0 ? "" : "~") + SellLogic.format(r.price / r.lot) + " $";
    }

    private void addPage(GuiGraphics g, int mouseX, int mouseY) {
        int top = y + HEAD + 4;
        Market.draw(g, L.t("1. Pick an item", "1. Choisis un objet"), slotsX, top + 1, Market.SOFT);
        int over = slotAt(mouseX, mouseY);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory(i);
            int sx = slotX(i), sy = slotY(i);
            Market.box(g, sx, sy, SLOT - 1, SLOT - 1, i == picked ? Market.GOLD_DARK : i == over ? Market.HOVER : Market.CARD,
                    i == picked ? Market.GOLD : Market.LINE);
            if (stack.isEmpty()) continue;
            g.pose().pushPose();
            g.pose().translate(sx + 0.5f, sy + 0.5f, 0);
            g.renderItem(stack, 0, 0);
            g.renderItemDecorations(Ui.font(), stack, 0, 0);
            g.pose().popPose();
            // Point vert : déjà consigné.
            if (known[i]) g.fill(sx + 1, sy + 1, sx + 4, sy + 4, Market.GREEN);
        }
        int legend = slotsY + 4 * SLOT + 9;
        g.fill(slotsX, legend + 2, slotsX + 3, legend + 5, Market.GREEN);
        Market.draw(g, L.t("Already saved", "Déjà consigné"), slotsX + 7, legend, Market.DIM);

        ItemStack stack = inventory(picked);
        Market.box(g, formX, top, formW, 28, Market.CARD, Market.LINE);
        if (stack.isEmpty()) {
            Market.center(g, L.t("Click an item on the left", "Clique un objet à gauche"), formX + formW / 2,
                    top + 10, formW - 8, Market.DIM);
        } else {
            g.renderItem(stack, formX + 6, top + 6);
            name(g, stack, formX + 26 + (formW - 32) / 2, top + 10, formW - 32, 0.7f);
        }
        Market.draw(g, L.t("2. Items per lot: %s", "2. Objets par lot : %s").formatted(lot), formX, top + 36, Market.SOFT);
        int under = top + 48 + 38;
        Market.draw(g, L.t("3. Price of one lot", "3. Prix d'un lot"), formX, under, Market.SOFT);
        Market.field(g, priceBox);
        if (price.isBlank()) return;
        long value = SellLogic.parsePrice(price);
        Market.center(g, value < 0 ? L.t("Invalid price", "Prix invalide") : "= " + SellLogic.format(value) + " $",
                formX + formW / 2, top + 48 + 70, formW, value < 0 ? Market.RED : Market.GOLD);
    }
}
