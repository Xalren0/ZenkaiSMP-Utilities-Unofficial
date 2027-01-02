package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.craft.BlockEngine;
import fr.zenkaismputilities.craft.KeyForge;
import fr.zenkaismputilities.craft.KeyForgeScreen;
import fr.zenkaismputilities.craft.SmeltEngine;
import fr.zenkaismputilities.craft.SmeltScreen;
import fr.zenkaismputilities.item.DropRules;
import fr.zenkaismputilities.item.DropScreen;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.market.SellEngine;
import fr.zenkaismputilities.market.SellScreen;
import fr.zenkaismputilities.ui.Motion;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import fr.zenkaismputilities.world.PlanetScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

/** All the automated menus in one place: selling, workshop, planets, drops, vaults. */
public final class ToolsScreen extends ZScreen {
    private static final String IMAGES = ZenkaiSMPUtilities.ID + ":textures/gui/auto/";
    /** Image of this screen, for the wheel and the menu. */
    public static final String ICON = IMAGES + "auto.png";
    private static final int GAP = 5, HEAD = 50, COLUMNS = 5, ROWS = 2;
    /** Numbers of the cards, in the original order: the order of the player is saved with them, they never change. */
    public static final int[][] CARDS = {{0, 1, 2, 3, 4, 5, 6, 7, 8, 9}};
    /** The last menu was opened from here: its Back button returns here. */
    private static boolean from;

    private final MenuDrag drag = new MenuDrag();
    private final double openedAt = Motion.now();
    private Card[] cards;
    private int y, w, image;

    public ToolsScreen() {
        super(L.t("Auto menus"));
        from = true;
        Motion.open();
    }

    /** Where the Back button of an automated menu goes. */
    public static Screen back() {
        return from ? new ToolsScreen() : ConfigScreen.back();
    }

    static void leave() {
        from = false;
    }

    @Override
    protected void init() {
        int cardW = Math.min(104, (width - 16 - (COLUMNS - 1) * GAP) / COLUMNS), cardH = Math.min(92, (height - HEAD - 34 - GAP) / ROWS);
        w = cardW * COLUMNS + GAP * (COLUMNS - 1);
        int h = HEAD + ROWS * cardH + GAP + 26, x = (width - w) / 2;
        y = Math.max(4, (height - h) / 2);
        Settings s = Settings.get();
        cards = new Card[]{
                new Card(cardW, cardH, "sell", L.t("Sell"), L.t("Your items to /ah, lot after lot"), SellEngine::running,
                        () -> SellEngine.stop(L.t("Stopped")), SellScreen::new).engine(),
                new Card(cardW, cardH, "smelt", L.t("Smelt"), L.t("Several items in a row"), SmeltEngine::running,
                        () -> SmeltEngine.stop(L.t("Stopped")), () -> new SmeltScreen(SmeltScreen.SMELT)).engine(),
                new Card(cardW, cardH, "blocks", L.t("Blocks"), L.t("Ingots and gems into blocks"), () -> s.craft.autoBlocks || BlockEngine.running(),
                        this::blocks, () -> new SmeltScreen(SmeltScreen.BLOCKS)),
                new Card(cardW, cardH, "recipes", L.t("Recipes"), L.t("Yours, crafted in one click"), null, null,
                        () -> new SmeltScreen(SmeltScreen.RECIPES)),
                new Card(cardW, cardH, "chests", L.t("Chests"), L.t("Everything your base holds"), null, null,
                        () -> new SmeltScreen(SmeltScreen.STOCK)),
                new Card(cardW, cardH, "planets", L.t("Planets"), L.t("What you destroyed, and the loot"),
                        () -> s.world.planetTracker, () -> s.world.planetTracker = !s.world.planetTracker, PlanetScreen::new),
                new Card(cardW, cardH, "drop", L.t("Auto drop"), L.t("The items you never want to keep"), () -> s.item.dropOn,
                        () -> {
                            s.item.dropOn = !s.item.dropOn;
                            if (s.item.dropOn && DropRules.LIST.get().isEmpty()) open(new DropScreen());
                        }, () -> new DropScreen()),
                new Card(cardW, cardH, "favorites", L.t("Favorite items"), L.t("The items you can no longer drop"),
                        () -> s.item.favoriteItems, () -> s.item.favoriteItems = !s.item.favoriteItems,
                        () -> new DropScreen(DropScreen.KEEP)),
                new Card(cardW, cardH, "keycraft", "Keycraft", L.t("Keys, made from your chests"), KeyForge::running,
                        () -> KeyForge.stop(L.t("Stopped")), KeyForgeScreen::new).engine(),
                new Card(cardW, cardH, "vault", L.t("Auto vault"), L.t("Chosen items go to your vaults"),
                () -> s.item.vaultOn || VaultRun.running(),
                        this::vault, () -> new DropScreen(DropScreen.VAULT))};
        // Large images when the longest text still fits below them.
        image = 32;
        for (Card card : cards) if (!card.fits(32)) image = 16;
        for (Card card : cards) if (!card.fits(image)) card.setTooltip(Tooltip.create(Ui.text(card.text)));
        drag.clear();
        List<Integer> order = order().get(0);
        for (int i = 0; i < order.size(); i++) {
            Card card = cards[order.get(i)];
            card.setPosition(x + i % COLUMNS * (cardW + GAP), y + HEAD + i / COLUMNS * (cardH + GAP));
            card.rank = i;
            addRenderableWidget(card);
            drag.add(new MenuDrag.Place(order.get(i), 0, i, card.getX(), card.getY(), cardW, cardH));
        }
        int by = y + HEAD + ROWS * cardH + GAP + 8, bw = Math.min(110, (w - GAP) / 2);
        addRenderableWidget(new Ui.Btn(width / 2 - bw - 3, by, bw, L.t("Mod menu"), "", () -> open(new ConfigScreen())));
        addRenderableWidget(new Ui.Btn(width / 2 + 3, by, bw, L.t("Settings"), "", () -> open(ConfigScreen.items()))
                .tip(L.t("Their settings: automatic blocks, buttons, vaults.")));
    }

    private void blocks() {
        var craft = Settings.get().craft;
        craft.autoBlocks = !craft.autoBlocks && !BlockEngine.running();
        if (craft.autoBlocks) BlockEngine.retry();
        else BlockEngine.stop(L.t("Stopped"));
    }

    /** Without any item in its list, it would stay on and do nothing: its screen opens to choose them. */
    private void vault() {
        var item = Settings.get().item;
        item.vaultOn = !item.vaultOn && !VaultRun.running();
        if (!item.vaultOn) VaultRun.stop(L.t("Stopped"));
        else if (VaultRun.LIST.get().isEmpty()) open(new DropScreen(DropScreen.VAULT));
    }

    private static List<List<Integer>> order() {
        return MenuLogic.clean(List.of(Settings.get().menu.toolOrder), CARDS);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Motion.frame();
        backdrop(g);
        // The world steps back behind the cards, like on the home page of the menu.
        if (!Theme.behind(g, width, height, Motion.fade(openedAt, 160)))
            g.fill(0, 0, width, height, Theme.veil((int) (0xA8 * Motion.fade(openedAt, 160)) << 24));
        int plate = Math.min(200, w), left = width / 2 - plate / 2;
        Ui.frame(g, left, y, plate, 24);
        Ui.drawIcon(g, ICON, left + 7, y + 4);
        Ui.center(g, getTitle().getString(), width / 2 + 8, y + 8, plate - 44, 0xFF5BE4F0);
        Ui.center(g, L.t("Click to open, drag to move. The switches turn on and off."), width / 2, y + 33, w, Ui.SOFT);
        for (var each : renderables) each.render(g, mouseX, mouseY, partialTick);
        if (drag.held() >= 0) drag.draw(g, mouseX, mouseY, cards[drag.held()].icon);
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
        if (clicked >= 0) cards[clicked].press(mouseX, mouseY);
        else if (next != null) {
            Settings.get().menu.toolOrder = new ArrayList<>(next.get(0));
            Settings.get().save();
            rebuildWidgets();
        }
        return true;
    }

    private final class Card extends MenuRows.Press {
        private final String icon, name, text;
        /** Cut only once, when the screen opens. */
        private final List<FormattedCharSequence> lines;
        /** What the switch shows and does; null without one. */
        private final BooleanSupplier on;
        private final Runnable flip;
        private boolean engine;
        private final Supplier<Screen> screen;
        private int rank;

        Card(int w, int h, String image, String name, String text, BooleanSupplier on, Runnable flip, Supplier<Screen> screen) {
            super(0, 0, w, h, name);
            this.icon = IMAGES + image + ".png";
            this.name = name;
            this.text = text;
            this.lines = Ui.split(text, w - 10);
            this.on = on;
            this.flip = flip;
            this.screen = screen;
        }

        private boolean fits(int size) {
            return size + 27 + lines.size() * 10 <= height;
        }

        /** It starts from its own screen, where the player chooses: here, it can only be stopped. */
        private Card engine() {
            engine = true;
            return this;
        }

        private boolean switched() {
            return on != null && (!engine || on.getAsBoolean());
        }

        private boolean overSwitch(double mouseX, double mouseY) {
            return switched() && mouseX >= getX() + width - MenuRows.PILL - 7 && mouseX < getX() + width && mouseY >= getY() && mouseY < getY() + 19;
        }

        private void press(double mouseX, double mouseY) {
            if (!overSwitch(mouseX, mouseY)) {
                onPress();
                return;
            }
            boolean was = on.getAsBoolean();
            flip.run();
            if (on.getAsBoolean() != was) Ui.Toggle.flipped(name, getX() + width - 4 - MenuRows.PILL / 2, getY() + 9, !was);
            Settings.get().save();
        }

        @Override
        public void onPress() {
            open(screen.get());
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            double k = Motion.at(openedAt, rank * 20, 200);
            if (k <= 0) return;
            boolean hover = isHoveredOrFocused();
            int left = getX(), top = getY(), middle = left + width / 2, size = image;
            g.pose().pushPose();
            g.pose().translate(0, (1 - Motion.out(k)) * 14, 0);
            Ui.card(g, left, top, width, height, hover);
            if (switched()) {
                if (overSwitch(mouseX, mouseY)) g.fill(left + width - MenuRows.PILL - 6, top + 2, left + width - 2, top + 17, Ui.EDGE);
                Ui.Toggle.pill(g, left + width - MenuRows.PILL - 4, top + 4, on.getAsBoolean(), name);
            }
            g.pose().pushPose();
            g.pose().translate(middle - size / 2f, top + 8, 0);
            g.pose().scale(size / 16f, size / 16f, 1f);
            Ui.drawIcon(g, icon, 0, 0);
            g.pose().popPose();
            int line = top + size + 14;
            Ui.center(g, name, middle, line, width - 8, hover ? Ui.TEXT : Ui.VALUE);
            for (int i = 0; fits(size) && i < lines.size(); i++) {
                Ui.draw(g, lines.get(i), middle - Ui.font().width(lines.get(i)) / 2, line + 13 + i * 10, Ui.SOFT);
            }
            g.pose().popPose();
        }
    }
}
