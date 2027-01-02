package fr.zenkaismputilities.menu;

import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.Heart;
import fr.zenkaismputilities.core.KeyBind;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudAlpha;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.tips.TipsScreen;
import fr.zenkaismputilities.ui.Motion;
import fr.zenkaismputilities.ui.CustomScreen;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import org.lwjgl.glfw.GLFW;

/**
 * The menu, on three levels: seven Dragon Balls, the functions of a ball, the settings of a function. A search goes through everything.
 * Buttons are at their final place from the first frame: the animations only move the drawing.
 */
public final class ConfigScreen extends ConfigTabs {
    /** Pages: 0 is the home page, 1 to 7 the balls. */
    private static final int HOME = 0, STARS = MenuMap.BALLS + 1;
    /** Order in which the settings are listed: those of the settings without a place follow. */
    private static final int[] TABS = {0, 1, SKINS, 9, 2, COMBAT, 6, 4, KEYS, 7, 5};
    private static final int GAP = 4, LINE = 18, SHEET = 230;

    /** Kept when coming back from another screen. */
    private static int page, scroll, sheetScroll;
    private static String sheet, search = "";

    private final Map<String, Entry> catalog = new LinkedHashMap<>();
    private List<MenuMap.Ball> balls = List.of();
    /** Settings of each function, by its identifier. */
    private final Map<String, List<Entry>> settings = new HashMap<>();
    private final MenuDrag drag = new MenuDrag();
    private final List<MenuRows.Card> cards = new ArrayList<>();
    /** Drawn behind an open sheet, without answering the mouse. */
    private final List<Renderable> behind = new ArrayList<>();
    private EditBox searchBox;

    private int x, y, w, h;
    private int sheetX, sheetY, sheetH, lines, over;
    private MenuMap.Fn shown;
    /** The open sheet came by itself, see words(). */
    private boolean alone;

    /** Start of each movement. */
    private final double openedAt = Motion.now();
    private double homeAt, flyAt, panelAt = Motion.LONG_AGO, rowsAt = Motion.LONG_AGO, sheetAt = Motion.LONG_AGO, changedAt;
    private double fromX, fromY, underline = -1, ringAt = Motion.LONG_AGO;

    /** Opened by the player: always on the home page. */
    public ConfigScreen() {
        page = HOME;
        sheet = null;
        search = "";
        scroll = sheetScroll = 0;
        homeAt = flyAt = changedAt = Motion.now();
        Motion.open();
    }

    private ConfigScreen(double done) {
        homeAt = flyAt = changedAt = done;
        Motion.open();
    }

    /** The menu as the player left it, coming back from another screen. */
    public static ConfigScreen back() {
        return new ConfigScreen(Motion.LONG_AGO);
    }

    /** Straight to the ball of the automated menus. */
    static ConfigScreen items() {
        ConfigScreen screen = back();
        page = MenuMap.ITEMS;
        sheet = null;
        search = "";
        scroll = 0;
        return screen;
    }

    /** Straight to the words of the author, at the bottom of their page. */
    public static ConfigScreen words() {
        ConfigScreen screen = back();
        page = MenuMap.BALLS;
        sheet = MenuMap.NEWS;
        search = "";
        // Brought back to the last line by layout.
        sheetScroll = Integer.MAX_VALUE / 2;
        screen.sheetAt = Motion.now();
        screen.alone = true;
        return screen;
    }

    // ------------------------------------------------------------------ content

    /** Lists all the settings: once in English for the identifiers, once in the language of the player, in the same order. */
    private void collect() {
        List<Entry> english = L.english(() -> list(TABS)), mine = list(TABS);
        catalog.clear();
        for (int i = 0; i < mine.size(); i++) catalog.putIfAbsent(english.get(i).id(), mine.get(i).named(english.get(i).id()));
        // The fast spell left the Wheel tab: the player's favourites follow it.
        List<String> favorites = Settings.get().menu.favorites;
        favorites.replaceAll(id -> id.startsWith("2:") && !catalog.containsKey(id) && catalog.containsKey(COMBAT + id.substring(1))
                ? COMBAT + id.substring(1) : id);
        place();
    }

    /** Gives its settings to each function. One that the map does not know gets its own row, in the ball of its former tab. */
    private void place() {
        balls = MenuMap.balls();
        settings.clear();
        Set<String> placed = new HashSet<>();
        for (MenuMap.Ball ball : balls) for (MenuMap.Fn fn : ball.functions()) placed.addAll(fn.settings());
        List<List<MenuMap.Fn>> functions = new ArrayList<>();
        for (MenuMap.Ball ball : balls) {
            List<MenuMap.Fn> list = new ArrayList<>();
            for (MenuMap.Fn fn : ball.functions()) {
                List<Entry> found = new ArrayList<>();
                for (String id : fn.settings()) if (catalog.containsKey(id)) found.add(catalog.get(id));
                for (Entry entry : catalog.values()) if (fn.id().equals(entry.place()) && !placed.contains(entry.id())) found.add(entry);
                if (found.isEmpty()) continue;
                settings.put(fn.id(), found);
                list.add(fn);
            }
            functions.add(list);
        }
        for (Entry entry : catalog.values()) {
            if (placed.contains(entry.id()) || entry.place() != null) continue;
            MenuMap.Fn fn = new MenuMap.Fn(entry.id(), "minecraft:nether_star", entry.label(), "", true, false, "", List.of(entry.id()));
            settings.put(fn.id(), List.of(entry));
            functions.get(MenuMap.home(entry.tab()) - 1).add(fn);
        }
        List<MenuMap.Ball> all = new ArrayList<>();
        for (int i = 0; i < balls.size(); i++) all.add(new MenuMap.Ball(balls.get(i).name(), balls.get(i).phrase(), functions.get(i)));
        balls = all;
    }

    /** Settings shown in the sheet of a function: a key only once, and all the keys of the mod in Keybinds. */
    private List<Entry> inSheet(MenuMap.Fn fn) {
        List<Entry> wanted = new ArrayList<>(settings.get(fn.id()));
        if (fn.id().equals(MenuMap.KEYS)) for (Entry entry : catalog.values()) if (entry.key() != null) wanted.add(entry);
        List<String> favorites = Settings.get().menu.favorites;
        Map<KeyMapping, Integer> keys = new HashMap<>();
        List<Entry> list = new ArrayList<>();
        for (Entry entry : wanted) {
            Integer twin = entry.key() == null ? null : keys.putIfAbsent(entry.key(), list.size());
            if (twin == null) list.add(entry);
            // The same key under two former identifiers: the one that is a favourite keeps its star.
            else if (favorites.contains(entry.id())) list.set(twin, entry);
        }
        return list;
    }

    private MenuMap.Fn function(String id) {
        for (MenuMap.Ball ball : balls) for (MenuMap.Fn fn : ball.functions()) if (fn.id().equals(id)) return fn;
        return null;
    }

    private boolean searching() {
        return !search.isBlank();
    }

    @Override
    protected void init() {
        // Opening the menu never changes the player's view (F5 or free look).
        ToolsScreen.leave();
        collect();
        rows.clear();
        behind.clear();
        cards.clear();
        drag.clear();
        shown = sheet == null || searching() ? null : function(sheet);
        if (!searching() && page == HOME && shown == null) home();
        else {
            w = Math.min(456, width - 8);
            h = Math.min(290, height - 8);
            x = (width - w) / 2;
            y = (height - h) / 2;
            head();
            if (searching()) results();
            else if (page == STARS) favorites();
            else if (page != HOME) functions();
        }
        if (shown != null) sheet();
    }

    /** A widget of the page: under an open sheet, it is only drawn. */
    private <T extends AbstractWidget> T put(T widget) {
        if (shown == null) addRenderableWidget(widget);
        else behind.add(widget);
        return widget;
    }

    /** The hearts, the clock and the hotbar would show through the menu. They stay for the settings seen at once. */
    public static boolean covers() {
        var screen = Minecraft.getInstance().screen;
        return screen instanceof ToolsScreen || screen instanceof TipsScreen || screen instanceof CustomScreen || screen instanceof NewsScreen
                || screen instanceof ConfigScreen menu && (menu.shown == null || !menu.shown.live());
    }

    // ------------------------------------------------------------------ home page

    private void home() {
        int gap = GAP, cardW = Math.min(124, (width - 12 - 3 * gap) / 4), cardH = Math.min(98, (height - 66) / 2);
        boolean narrow = cardW < 104;
        w = cardW * 4 + gap * 3;
        h = 50 + cardH * 2 + 6;
        x = (width - w) / 2;
        y = Math.max(4, (height - h) / 2);
        // Room is kept on both sides, for the guide and the automatic menus.
        int field = Math.min(260, w - 144);
        String hint = L.t("Search a feature: lock, vault, aura...");
        addSearch((width - field) / 2, y + 29, field, Ui.width(hint) > field - 10 ? L.t("Search...") : hint);
        int side = Math.min(96, (w - field) / 2 - 6);
        addRenderableWidget(new Market.Button(x, y + 29, side, 16, () -> L.t("Guide"), () -> open(new TipsScreen())).icon("minecraft:writable_book")
                .lit(() -> true).tip(L.t("What to do, how to get stronger, and all the useful commands. Also: /zmputips.")));
        addRenderableWidget(new Market.Button(x + w - side, y + 29, side, 16, () -> L.t("Auto menus"), () -> open(new ToolsScreen()))
                .tip(L.t("Sell, smelt, blocks, recipes, chests, planets, drops, vaults: all in one place. Also: /zmpuauto.")));
        List<Integer> order = MenuMap.order();
        for (int i = 0; i < order.size(); i++) {
            int ball = order.get(i), cx = x + i % 4 * (cardW + gap), cy = y + 50 + i / 4 * (cardH + 6);
            MenuMap.Ball about = balls.get(ball - 1);
            MenuRows.Card card = new MenuRows.Card(cx, cy, cardW, cardH, ball, i, about, about.functions().size(), narrow,
                    () -> enter(ball));
            card.since = homeAt;
            cards.add(addRenderableWidget(card));
            drag.add(new MenuDrag.Place(ball, 0, i, cx, cy, cardW, cardH));
        }
        int cx = x + 3 * (cardW + gap), cy = y + 50 + cardH + 6;
        MenuRows.Stars stars = addRenderableWidget(new MenuRows.Stars(cx, cy, cardW, cardH,
                () -> go(STARS, cx + cardW / 2.0, cy + cardH / 2.0)));
        stars.since = homeAt;
        int at = cy + 24;
        for (String id : Settings.get().menu.favorites) {
            Entry entry = catalog.get(id);
            if (entry == null) continue;
            if (at + 17 > cy + cardH) break;
            addRenderableWidget(new MenuRows.Quick(cx + 4, at, cardW - 7, entry, stars::onPress)).since = homeAt;
            at += Math.min(20, (cardH - 26) / 3);
        }
    }

    private void enter(int ball) {
        for (MenuRows.Card card : cards) {
            if (card.ball != ball) continue;
            Motion.burst(card.ballX(), card.ballY(), 22, 60, 450);
            go(ball, card.ballX(), card.ballY());
            return;
        }
        go(ball, width / 2.0, height / 2.0);
    }

    /** Opens a page, which comes out of the place clicked. */
    private void go(int next, double fromX, double fromY) {
        this.fromX = fromX;
        this.fromY = fromY;
        panelAt = ringAt = Motion.now();
        show(next);
    }

    private void show(int next) {
        page = next;
        sheet = null;
        search = "";
        searchBox = null;
        scroll = sheetScroll = 0;
        confirming = null;
        binding = null;
        rowsAt = changedAt = Motion.now();
        rebuildWidgets();
    }

    private void toHome() {
        homeAt = Motion.now();
        panelAt = Motion.LONG_AGO;
        underline = -1;
        show(HOME);
    }

    // ------------------------------------------------------------------ pages

    private void head() {
        put(new Market.Button(x + 8, y + 8, Math.min(66, w / 5), 16, () -> L.t("Home"), this::toHome));
        int field = Math.min(130, w / 4);
        addSearch(x + w - 8 - field, y + 8, field, L.t("Search..."));
    }

    /** The same field is put back after each letter: the cursor does not move. */
    private void addSearch(int left, int top, int wide, String hint) {
        if (searchBox == null) {
            searchBox = Market.input(left, top, wide, L.t("Search"), hint, 40);
            searchBox.setValue(search);
            searchBox.setResponder(text -> {
                if (text.equals(search)) return;
                search = text;
                scroll = 0;
                confirming = null;
                binding = null;
                rebuildWidgets();
                setFocused(searchBox);
            });
        }
        searchBox.setX(left + 5);
        searchBox.setY(top + 4);
        searchBox.setWidth(wide - 10);
        put(searchBox);
    }

    private int top() {
        return y + 31;
    }

    private void functions() {
        List<MenuMap.Fn> list = balls.get(page - 1).functions();
        int foot = y + h - 23, room = foot - 4 - top(), count = (list.size() + 1) / 2, step = Math.max(30, Math.min(40, room / count));
        lines = Math.max(1, room / step);
        over = Math.max(0, count - lines);
        scroll = Math.max(0, Math.min(scroll, over));
        int half = (w - 16 - GAP - (over > 0 ? 6 : 0)) / 2;
        for (int i = scroll * 2; i < list.size() && i < (scroll + lines) * 2; i++) {
            MenuMap.Fn fn = list.get(i);
            put(new MenuRows.Fn(x + 8 + i % 2 * (half + GAP), top() + (i / 2 - scroll) * step, half, step - 3, fn, settings.get(fn.id()),
                    () -> openSheet(fn)));
        }
        String name = L.t("Reset: %s").formatted(balls.get(page - 1).name());
        boolean asked = name.equals(confirming);
        put(new Ui.Btn(x + 8, foot, Math.min(170, w / 2 - 20), asked ? L.t("Click again to confirm") : name, "", () -> {
            if (asked) for (MenuMap.Fn fn : balls.get(page - 1).functions()) reset(fn, settings.get(fn.id()), false);
            confirming = asked ? null : name;
            rebuildWidgets();
        }).tip(L.t("Options and keys of this category only. Your presets, lists, wheels, layout and password stay.")));
        int size = 14, start = x + w - 8 - MenuMap.BALLS * (size + 4) + 4;
        List<Integer> order = MenuMap.order();
        for (int i = 0; i < order.size(); i++) {
            int ball = order.get(i);
            put(new MenuRows.Mini(start + i * (size + 4), foot + 1, size, ball, balls.get(ball - 1).name(), () -> show(ball)));
        }
    }

    private void reset(MenuMap.Fn fn, List<Entry> list, boolean all) {
        MenuReset.run(fn, all);
        KeyMapping[] keys = list.stream().map(Entry::key).filter(key -> key != null).toArray(KeyMapping[]::new);
        if (keys.length > 0) ModKeys.reset(keys);
    }

    private void openSheet(MenuMap.Fn fn) {
        sheet = fn.id();
        sheetScroll = 0;
        confirming = null;
        binding = null;
        sheetAt = Motion.now();
        rebuildWidgets();
    }

    private void closeSheet() {
        alone = false;
        sheet = null;
        confirming = null;
        binding = null;
        copied = false;
        rebuildWidgets();
    }

    /** One column of settings, for the search and the favourites. */
    private void column(int foot) {
        int room = foot - top();
        lines = Math.max(1, room / LINE);
        over = Math.max(0, rows.size() - lines);
        scroll = Math.max(0, Math.min(scroll, over));
        rowW = Math.min(320, w - 26);
        for (int i = 0; i < lines && i + scroll < rows.size(); i++) rows.get(i + scroll).add(x + (w - rowW) / 2, top() + i * LINE, rowW);
    }

    private void results() {
        for (int number : MenuMap.order()) {
            MenuMap.Ball ball = balls.get(number - 1);
            for (MenuMap.Fn fn : ball.functions()) {
                String title = ball.name() + " > " + fn.name();
                List<Entry> found = new ArrayList<>();
                // Names before descriptions.
                for (int wanted = 3; wanted > 0; wanted--) {
                    for (Entry entry : settings.get(fn.id())) {
                        if (SearchLogic.score(search, entry.label(),
                                entry.tip() + ' ' + entry.id() + ' ' + title + ' ' + fn.phrase()) == wanted) found.add(entry);
                    }
                }
                if (found.isEmpty()) continue;
                rows.add((left, top, wide) -> addRenderableWidget(new MenuRows.Title(left, top, wide, title, () -> {
                    show(number);
                    if (settings.get(fn.id()).size() > 1) openSheet(fn);
                })));
                for (Entry entry : found) rows.add(starred(entry.id(), entry.row()));
            }
        }
        if (rows.isEmpty()) note(L.t("No setting found."));
        column(y + h - 6);
    }

    private void favorites() {
        for (String id : Settings.get().menu.favorites) if (catalog.containsKey(id)) rows.add(starred(id, catalog.get(id).row()));
        note(rows.isEmpty() ? L.t("Click the star in front of a setting to put it here.") : "");
        column(y + h - 26);
        addRenderableWidget(new Ui.Btn(x + w / 2 - 90, y + h - 23, 180, L.t("Stop automatic trips"), "", () -> {
            Quick.off(null);
            rebuildWidgets();
        }).tip(L.t("Turns off at once: automatic teleport, leaving and joining dungeons. Also: /zmpuoff.")));
    }

    // ------------------------------------------------------------------ sheet of a function

    private void sheet() {
        List<Entry> list = inSheet(shown);
        rows.clear();
        rowW = SHEET - 20;
        for (Entry entry : list) rows.add(starred(entry.id(), entry.row()));
        if (shown.id().equals(MenuMap.NEWS)) withLove();
        boolean resets = !MenuReset.fields(shown).isEmpty() || list.stream().anyMatch(entry -> entry.key() != null);
        int around = 42 + (resets ? 22 : 6);
        lines = Math.max(1, Math.min(rows.size(), (height - 12 - around) / LINE));
        over = rows.size() - lines;
        sheetScroll = Math.max(0, Math.min(sheetScroll, over));
        sheetH = around + lines * LINE;
        sheetX = shown.live() ? width - SHEET - 6 : (width - SHEET) / 2;
        sheetY = (height - sheetH) / 2;
        addRenderableWidget(new Market.Button(sheetX + SHEET - 23, sheetY + 7, 16, 16, () -> L.t("Close"), this::closeSheet).cross());
        for (int i = 0; i < lines; i++) rows.get(i + sheetScroll).add(sheetX + 8, sheetY + 40 + i * LINE, rowW);
        if (!resets) return;
        String name = L.t("Back to the original");
        boolean asked = name.equals(confirming);
        addRenderableWidget(new Ui.Btn(sheetX + SHEET / 2 - 80, sheetY + sheetH - 22, 160, asked ? L.t("Click again to confirm") : name,
                "", () -> {
            if (asked) reset(shown, list, true);
            confirming = asked ? null : name;
            rebuildWidgets();
        }).tip(MenuReset.owns(shown) ? L.t("The settings and keys shown here. What you made here (list, layout, wheels, password) is emptied too.")
                : L.t("Only the settings and keys shown here.")));
    }

    // ------------------------------------------------------------------ keyboard and mouse

    private void bind(InputConstants.Key key) {
        KeyBind.set(binding, key);
        binding = null;
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                binding = null;
                rebuildWidgets();
            } else {
                // These keys are optional: Delete removes them.
                boolean none = ModKeys.optional(binding) && keyCode == GLFW.GLFW_KEY_DELETE;
                bind(none ? InputConstants.UNKNOWN : InputConstants.getKey(keyCode, scanCode));
            }
            return true;
        }
        // Opened on this page by itself: one press is enough to leave.
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && alone && shown != null) {
            onClose();
            return true;
        }
        // Escape goes up one level: search, sheet, page, then the game.
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && (!search.isEmpty() || shown != null || page != HOME)) {
            if (!search.isEmpty()) searchBox.setValue("");
            else if (shown != null) closeSheet();
            else toHome();
            return true;
        }
        int ball = keyCode - GLFW.GLFW_KEY_0;
        boolean typing = getFocused() instanceof EditBox;
        if (!typing && modifiers == 0 && ball >= 1 && ball <= MenuMap.BALLS && !ModKeys.MENU.matches(keyCode, scanCode)) {
            Sfx.click();
            if (page == HOME && shown == null) enter(ball);
            else show(ball);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Writing on the home page starts a search. Not the letter of the key that has just opened the menu. */
    @Override
    public boolean charTyped(char letter, int modifiers) {
        if (page == HOME && shown == null && binding == null && !(getFocused() instanceof EditBox) && Character.isLetter(letter)
                && Motion.now() - changedAt > 150) setFocused(searchBox);
        return super.charTyped(letter, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (binding != null) {
            bind(InputConstants.Type.MOUSE.getOrCreate(button));
            return true;
        }
        // A click ends the movements in progress.
        homeAt = flyAt = panelAt = rowsAt = sheetAt = Motion.LONG_AGO;
        for (MenuRows.Card card : cards) card.since = homeAt;
        // A card opens on release: until then, it can be moved.
        if (button == 0 && drag.press(mouseX, mouseY)) return true;
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (shown == null || mouseX >= sheetX && mouseX < sheetX + SHEET && mouseY >= sheetY && mouseY < sheetY + sheetH) return false;
        closeSheet();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return button == 0 && drag.drag(mouseX, mouseY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0 || drag.held() < 0) return super.mouseReleased(mouseX, mouseY, button);
        int clicked = drag.clicked();
        List<List<Integer>> next = drag.drop(mouseX, mouseY, List.of(MenuMap.order()));
        if (clicked >= 0 || next != null) Sfx.click();
        if (clicked >= 0) enter(clicked);
        else if (next != null) {
            Settings.get().menu.ballOrder = next.get(0);
            Settings.get().save();
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (over <= 0 || page == HOME && !searching() && shown == null) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        int step = (int) Math.signum(scrollY);
        if (shown != null) sheetScroll -= step;
        else scroll -= step;
        rebuildWidgets();
        return true;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Motion.frame();
        backdrop(g);
        boolean themed = (shown == null || !shown.live()) && Theme.behind(g, width, height, Motion.fade(openedAt, 160));
        // Reduced animations: a simple fade on each change of page.
        boolean fade = Motion.level() == Motion.REDUCED;
        if (fade) HudAlpha.begin(g, Motion.fade(changedAt, 100));
        if (shown == null) {
            if (page == HOME && !searching()) drawHome(g, themed, mouseX, mouseY, partialTick);
            else drawPage(g, mouseX, mouseY, partialTick);
        } else drawSheet(g, mouseX, mouseY, partialTick);
        if (fade) HudAlpha.end(g);
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        ring(g);
        Motion.sparks(g);
        g.pose().popPose();
        if (drag.held() >= 0) drag.draw(g, mouseX, mouseY, MenuMap.icon(drag.held()));
    }

    private void drawHome(GuiGraphics g, boolean themed, int mouseX, int mouseY, float partialTick) {
        // The world and its interface step back behind the cards.
        if (!themed) g.fill(0, 0, width, height, Theme.veil((int) (0xA8 * Motion.fade(homeAt, 160)) << 24));
        double down = Motion.out(Motion.at(homeAt, 0, 220));
        int plate = Math.min(200, w), left = width / 2 - plate / 2, top = (int) (y - (1 - down) * 40);
        Ui.frame(g, left, top, plate, 24);
        g.blit(Ui.EMBLEM, left + 6, top + 3, 18, 18, 0f, 0f, 64, 64, 64, 64);
        Ui.center(g, ZenkaiSMPUtilities.NAME, width / 2 + 11, top + 8, plate - 40, 0xFF5BE4F0);
        // As long as this player ignores the author.
        if (Settings.get().menu.heartBroken) Heart.draw(g, left + plate + 12, top + 13, 2, 0.7, 0);
        Market.field(g, searchBox);
        for (Renderable each : renderables) each.render(g, mouseX, mouseY, partialTick);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        for (int i = 0; i < cards.size(); i++) {
            MenuRows.Card card = cards.get(i);
            double k = Motion.at(flyAt, i * 35, 380), go = Motion.out(k), cx = card.ballX(), cy = card.ballY();
            if (Motion.at(homeAt, i * 30, 1) <= 0 || k <= 0) continue;
            card.landed = k >= 1;
            MenuRows.ball(g, card.ball, width / 2.0 + (cx - width / 2.0) * go, height / 2.0 + (cy - height / 2.0) * go,
                    card.size() * (0.4 + 0.6 * go), (1 - go) * -360 + card.wobble());
        }
        g.pose().popPose();
    }

    private void drawPage(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        double k = Motion.out(Motion.at(panelAt, 0, 240));
        g.pose().pushPose();
        if (k < 1) {
            float scale = (float) (0.1 + 0.9 * k);
            g.pose().translate(fromX + (width / 2.0 - fromX) * k, fromY + (height / 2.0 - fromY) * k, 0);
            g.pose().scale(scale, scale, 1f);
            g.pose().translate(-width / 2.0, -height / 2.0, 0);
        }
        panel(g);
        for (Renderable each : renderables) sliding(g, each, rowsAt, top(), y + h - 26, mouseX, mouseY, partialTick);
        g.pose().popPose();
    }

    private void panel(GuiGraphics g) {
        // The scenery of a trophy already fills the screen, with its own frame.
        if (!Theme.art()) Ui.frame(g, x, y, w, h);
        String title = searching() ? L.t("Search") : page == STARS ? L.t("My favorites") : page == HOME ? "" : balls.get(page - 1).name();
        int middle = x + w / 2 - (w < 400 ? 4 : 0), room = Math.max(70, w - 2 * (Math.min(130, w / 4) + 34));
        if (!title.isEmpty()) Ui.banner(g, middle, y + 8, room, title);
        if (!searching() && page >= 1 && page <= MenuMap.BALLS) {
            int wide = Math.min(room, Math.max(80, Ui.width(title) + 34));
            MenuRows.halo(g, middle - wide / 2.0 - 12, y + 15.5, 16);
            MenuRows.ball(g, page, middle - wide / 2.0 - 12, y + 15.5, 17, 0);
            // The line under the small ball slides to the new one.
            int size = 14, start = x + w - 8 - MenuMap.BALLS * (size + 4) + 4, target = start + MenuMap.order().indexOf(page) * (size + 4);
            underline = underline < 0 || !Motion.full() ? target : underline + (target - underline) * Math.min(1, Motion.delta() * 18);
            g.fill((int) underline, y + h - 6, (int) underline + size, y + h - 4, Ui.ORANGE_LIGHT);
        }
        Market.field(g, searchBox);
        if (shown == null && over > 0) Ui.scrollbar(g, x + w - 9, top(), y + h - 27 - top(), scroll * LINE, over * LINE);
    }

    /** The rows come from the right, one after the other. */
    private void sliding(GuiGraphics g, Renderable each, double since, int from, int to, int mouseX, int mouseY, float partialTick) {
        double k = each instanceof AbstractWidget widget && widget.getY() >= from && widget.getY() < to
                ? Motion.at(since, (widget.getY() - from) * 0.75 + (widget.getX() > width / 2 && shown == null ? 12 : 0), 180) : 1;
        if (k <= 0) return;
        if (k >= 1) {
            each.render(g, mouseX, mouseY, partialTick);
            return;
        }
        g.pose().pushPose();
        g.pose().translate((1 - Motion.out(k)) * 26, 0, 0);
        each.render(g, mouseX, mouseY, partialTick);
        g.pose().popPose();
    }

    private void drawSheet(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // A setting seen at once: nothing hides the game.
        if (!shown.live()) {
            // See-through, the page would mix with the texts of the sheet.
            if (page != HOME && Theme.clear() == 0) {
                panel(g);
                for (Renderable each : behind) each.render(g, -1, -1, partialTick);
            }
            g.pose().pushPose();
            g.pose().translate(0, 0, 190);
            g.fill(0, 0, width, height, Theme.veil((int) (0xA0 * Motion.fade(sheetAt, 120)) << 24));
            g.pose().popPose();
        }
        double k = Motion.at(sheetAt, 0, 200);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        if (k < 1) {
            float scale = (float) (0.55 + 0.45 * Motion.back(k));
            g.pose().translate(sheetX + SHEET / 2f, sheetY + sheetH / 2f, 0);
            g.pose().scale(scale, scale, 1f);
            g.pose().translate(-sheetX - SHEET / 2f, -sheetY - sheetH / 2f, 0);
        }
        Ui.frame(g, sheetX, sheetY, SHEET, sheetH);
        Ui.banner(g, sheetX + SHEET / 2, sheetY + 8, SHEET - 60, shown.name());
        Ui.center(g, shown.phrase(), sheetX + SHEET / 2, sheetY + 28, SHEET - 24, Ui.SOFT);
        for (Renderable each : renderables) sliding(g, each, sheetAt, sheetY + 40, sheetY + 40 + lines * LINE, mouseX, mouseY, partialTick);
        Ui.scrollbar(g, sheetX + SHEET - 8, sheetY + 40, lines * LINE, sheetScroll * LINE, over * LINE);
        g.pose().popPose();
    }

    /** Ring of light where a ball has just been clicked. */
    private void ring(GuiGraphics g) {
        double k = Motion.at(ringAt, 0, 300);
        if (k >= 1) return;
        double r = 14 + 34 * Motion.out(k);
        int color = (int) (200 * (1 - k)) << 24 | Ui.GLOW;
        for (int i = 0; i < 32; i++) {
            double angle = Math.PI * i / 16;
            int px = (int) (fromX + Math.cos(angle) * r), py = (int) (fromY + Math.sin(angle) * r);
            g.fill(px, py, px + 2, py + 2, color);
        }
    }
}
