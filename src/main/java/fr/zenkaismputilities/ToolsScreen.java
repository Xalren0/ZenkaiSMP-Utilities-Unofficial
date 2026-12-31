package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Toutes les interfaces automatisées au même endroit : vente, atelier et planètes. */
public final class ToolsScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, GAP = 5, COLUMNS = 5, ROWS = 2;
    /** Numéros des cartes, dans l'ordre d'origine : l'ordre du joueur est enregistré avec, ils ne changent plus. */
    static final int[][] CARDS = {{0, 1, 2, 3, 4, 5, 6, 7, 8, 9}};
    private final MenuDrag drag = new MenuDrag();
    private Card[] cards;
    private int x, y, w, h;

    public ToolsScreen() {
        super(L.t("Auto menus", "Menus auto"));
    }

    @Override
    protected void init() {
        w = Math.min(560, width - 16);
        int room = height - Market.ABOVE - Market.BELOW - 2;
        int cardW = (w - 16 - (COLUMNS - 1) * GAP) / COLUMNS, cardH = Math.min(84, (room - HEAD - FOOT - 8 - GAP) / ROWS);
        h = HEAD + FOOT + 8 + GAP + ROWS * cardH;
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        cards = new Card[]{
                new Card(cardW, cardH, "minecraft:gold_ingot", L.t("Sell", "Vente"), L.t("Your items to /ah, lot after lot", "Tes objets à l'AH, lot après lot"),
                        SellEngine::running, SellScreen::new),
                new Card(cardW, cardH, "minecraft:blast_furnace", L.t("Smelt", "Cuisson"), L.t("Several items in a row", "Plusieurs objets à la suite"),
                        SmeltEngine::running, () -> new SmeltScreen(SmeltScreen.SMELT)),
                new Card(cardW, cardH, "minecraft:iron_block", L.t("Blocks", "Blocs"), L.t("Ingots and gems into blocks", "Lingots et gemmes en blocs"),
                        BlockEngine::running, () -> new SmeltScreen(SmeltScreen.BLOCKS)),
                new Card(cardW, cardH, "minecraft:crafting_table", L.t("Recipes", "Recettes"), L.t("Yours, crafted in one click", "Les tiennes, fabriquées en un clic"),
                        () -> false, () -> new SmeltScreen(SmeltScreen.RECIPES)),
                new Card(cardW, cardH, "minecraft:chest", L.t("Chests", "Coffres"), L.t("Everything your base holds", "Tout ce que ta base contient"),
                        () -> false, () -> new SmeltScreen(SmeltScreen.STOCK)),
                new Card(cardW, cardH, "minecraft:ender_eye", L.t("Planets", "Planètes"), L.t("What you destroyed, and the loot", "Ce que tu as détruit, et les loots"),
                        () -> false, PlanetScreen::new),
                new Card(cardW, cardH, "minecraft:hopper", L.t("Auto drop", "Jeter tout seul"), L.t("The items you never want to keep", "Les objets que tu ne veux jamais garder"),
                        () -> Settings.get().dropOn, () -> new DropScreen()),
                new Card(cardW, cardH, "minecraft:nether_star", L.t("Favorite items", "Objets favoris"), L.t("The items you can no longer drop", "Les objets que tu ne peux plus jeter"),
                        () -> false, () -> new DropScreen(DropScreen.KEEP)),
                new Card(cardW, cardH, "minecraft:tripwire_hook", "Keycraft", L.t("The /keyforge keys, made from nearby chests", "Les clés de /keyforge, depuis les coffres proches"),
                        KeyForge::running, KeyForgeScreen::new),
                new Card(cardW, cardH, "minecraft:ender_chest", L.t("Auto vault", "Vaults auto"), L.t("Chosen items go to your vaults", "Les objets choisis vont dans tes vaults"),
                        () -> Settings.get().vaultOn || VaultRun.running(), () -> new DropScreen(DropScreen.VAULT))};
        drag.clear();
        List<Integer> order = order().get(0);
        for (int i = 0; i < order.size(); i++) {
            Card card = cards[order.get(i)];
            card.setPosition(x + 8 + i % COLUMNS * (cardW + GAP), y + HEAD + 4 + i / COLUMNS * (cardH + GAP));
            addRenderableWidget(card);
            drag.add(new MenuDrag.Place(order.get(i), 0, i, card.getX(), card.getY(), cardW, cardH));
        }
        addRenderableWidget(new Market.Button(x + w - 8 - 16, y + 3, 16, 16, () -> L.t("Close", "Fermer"), this::onClose).cross());
        int by = y + h - FOOT + 4;
        addRenderableWidget(new Market.Button(x + 8, by, 54, 16, () -> L.t("Back", "Retour"), () -> open(new ConfigScreen())));
        addRenderableWidget(new Market.Button(x + w - 8 - 110, by, 110, 16, () -> L.t("Automations", "Automatismes"), () -> open(ConfigScreen.automations()))
                .tip(L.t("Their settings: automatic blocks, buttons, tracker.", "Leurs réglages : blocs automatiques, boutons, suivi.")));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, getTitle().getString());
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        String text = L.t("Click to open, drag to move", "Clique pour ouvrir, glisse pour déplacer");
        int room = w - 44;
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, Market.SOFT);
    }

    private static List<List<Integer>> order() {
        return MenuLogic.clean(List.of(Settings.get().toolOrder), CARDS);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return button == 0 && drag.press(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return button == 0 && drag.drag(mouseX, mouseY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0 || drag.held() < 0) return super.mouseReleased(mouseX, mouseY, button);
        int clicked = drag.clicked();
        List<List<Integer>> next = drag.drop(mouseX, mouseY, order());
        if (clicked >= 0 || next != null) Sfx.click();
        if (clicked >= 0) cards[clicked].onPress();
        else if (next != null) {
            Settings.get().toolOrder = next.get(0);
            Settings.get().save();
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (drag.held() >= 0) drag.draw(g, mouseX, mouseY, cards[drag.held()].id);
    }

    private final class Card extends AbstractButton {
        private final ItemStack icon;
        private final String id;
        private final String name;
        /** Coupé une seule fois, à l'ouverture. */
        private final List<FormattedCharSequence> lines;
        private final BooleanSupplier running;
        private final Supplier<Screen> screen;

        Card(int w, int h, String icon, String name, String text, BooleanSupplier running, Supplier<Screen> screen) {
            super(0, 0, w, h, Ui.text(name));
            this.icon = Ui.icon(icon);
            this.id = icon;
            this.name = name;
            this.lines = Ui.font().split(Ui.text(text), w - 10);
            this.running = running;
            this.screen = screen;
        }

        @Override
        public void onPress() {
            open(screen.get());
        }

        @Override
        public void playDownSound(SoundManager manager) {
            Sfx.click();
        }

        @Override
        public void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hover = isHoveredOrFocused(), busy = running.getAsBoolean();
            int left = getX(), top = getY(), middle = left + width / 2;
            Market.box(g, left, top, width, height, hover ? Market.HOVER : Market.CARD, hover || busy ? Market.GOLD : Market.LINE);
            // Icône en grand si la carte a la hauteur, sinon à sa taille normale.
            int size = height >= 74 ? 32 : 16;
            g.pose().pushPose();
            g.pose().translate(middle - size / 2f, top + 6, 0);
            g.pose().scale(size / 16f, size / 16f, 1f);
            g.renderItem(icon, 0, 0);
            g.pose().popPose();
            int line = top + size + 11;
            Market.center(g, name, middle, line, width - 8, hover ? Market.GOLD_LIGHT : Market.TEXT);
            for (int i = 0; i < lines.size() && line + 21 + i * 10 <= top + height; i++) {
                g.drawString(Ui.font(), lines.get(i), middle - Ui.font().width(lines.get(i)) / 2, line + 12 + i * 10, Market.DIM, true);
            }
        }
    }
}
