package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Carte du lobby (/lobbymap de ZenkaiExtra) : PNJ favoris et derniers visités dans son bandeau du bas, étoile dans sa
 * liste, et PNJ dans la roue. La téléportation reste la sienne : on choisit le PNJ et on appelle son propre bouton.
 */
public final class LobbyMap {
    private LobbyMap() {}

    private static final String SCREEN = "com.nonopichy.yggdrasilremake.client.zenkai.lobbymap.LobbyMapScreen";
    private static final String FACES = "zenkaiextra:textures/gui/lobbymap/faces/";
    static final String COMMAND = "lobbymap";
    static final int MAX_FAVORITES = 12, MAX_RECENT = 6;
    private static final int CELL = 16, ROW = 24;
    private static final String[] STAR = {"....#....", "....#....", "...###...", "#########", ".#######.", "..#####..", "..#####..", ".###.###.", ".#.....#."};

    private record Npc(Object pin, String id, String name, String face) {}

    private record Box(int x, int y, int w, int h) {
        boolean has(double mx, double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    /** Case du bandeau du bas. */
    private record Cell(Npc npc, int x, int y, boolean favorite) {}

    private static boolean broken;
    private static Screen shown;
    private static List<Npc> npcs = List.of();
    private static List<Cell> cells = List.of();
    private static int recentX = -1;
    /** PNJ demandé par la roue, en attente de la carte. */
    private static String asked;
    private static long askedAt;
    private static boolean byName;
    private static Screen travel;
    private static Npc target;

    private static boolean is(Screen screen) {
        return screen != null && screen.getClass().getName().equals(SCREEN);
    }

    // ------------------------------------------------------------------ réflexion

    private static Object get(Object from, String name) throws ReflectiveOperationException {
        Field field = from.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(from);
    }

    private static void set(Object to, String name, Object value) throws ReflectiveOperationException {
        Field field = to.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(to, value);
    }

    private static Object call(Object on, String name) throws ReflectiveOperationException {
        Method method = on.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(on);
    }

    private static Box box(Object rect) throws ReflectiveOperationException {
        return new Box((int) call(rect, "x"), (int) call(rect, "y"), (int) call(rect, "w"), (int) call(rect, "h"));
    }

    private static Npc npc(Object pin) throws ReflectiveOperationException {
        Object point = get(pin, "p");
        return new Npc(pin, (String) call(point, "id"), (String) call(point, "nome"), (String) call(point, "rosto"));
    }

    private static List<Npc> read(Screen screen) throws ReflectiveOperationException {
        List<Npc> list = new ArrayList<>();
        for (Object pin : (List<?>) get(screen, "todos")) list.add(npc(pin));
        return list;
    }

    /** La carte du serveur a changé : elle reste utilisable, sans nos ajouts. */
    private static void fail(Throwable why) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("Lobby map of ZenkaiExtra changed, favorites are off", why);
    }

    // ------------------------------------------------------------------ favoris, roue

    private static Npc find(String id) {
        for (Npc npc : npcs) if (npc.id.equals(id)) return npc;
        return null;
    }

    private static boolean favorite(Npc npc) {
        return Settings.get().npcFavorites.contains(npc.id);
    }

    private static void star(Npc npc) {
        List<String> list = Settings.get().npcFavorites;
        if (!list.remove(npc.id) && list.size() < MAX_FAVORITES) list.add(npc.id);
        Settings.get().save();
        Sfx.click();
        arrange();
    }

    private static String command(Npc npc) {
        return "/" + ClientEvents.NPC + " " + npc.id;
    }

    /** Numéro de la roue où est ce PNJ, 0 s'il n'y est pas. */
    private static int wheel(Npc npc) {
        List<List<Settings.Shortcut>> wheels = Settings.get().wheels;
        for (int i = 0; i < wheels.size(); i++) for (Settings.Shortcut s : wheels.get(i)) if (command(npc).equals(s.command.trim())) return i + 1;
        return 0;
    }

    private static void turnWheel(Npc npc) {
        Settings s = Settings.get();
        int wheel = wheel(npc);
        if (wheel > 0) s.wheels.get(wheel - 1).removeIf(shortcut -> command(npc).equals(shortcut.command.trim()));
        else s.place(new Settings.Shortcut(npc.name.length() > 14 ? npc.name.substring(0, 14).trim() : npc.name, command(npc), FACES + npc.face + ".png"));
        s.save();
        Sfx.click();
    }

    /** Appelé par la carte quand le joueur part vers un PNJ (compat.LobbyMapMixin). */
    public static void left(Object screen) {
        try {
            Object pin = get(screen, "escolhido");
            if (pin == null) return;
            String id = npc(pin).id;
            List<String> recent = Settings.get().npcRecent;
            recent.remove(id);
            recent.add(0, id);
            while (recent.size() > MAX_RECENT) recent.remove(recent.size() - 1);
            Settings.get().save();
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private static void go(Screen screen, Npc npc) {
        try {
            set(screen, "escolhido", npc.pin);
            call(screen, "ir");
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** Par son nom : l'identifiant du serveur n'est connu qu'une fois la carte reçue. Le nom exact passe avant un nom plus long. */
    private static Npc named(String name) {
        Npc close = null;
        for (Npc npc : npcs) {
            String shown = ChatLogic.plain(npc.name).trim().toLowerCase(Locale.ROOT);
            if (shown.equals(name)) return npc;
            if (close == null && shown.contains(name)) close = npc;
        }
        return close;
    }

    static void askNamed(String name) {
        ask(name);
        byName = true;
    }

    /** Depuis la roue : la carte est demandée au serveur, puis le voyage part sans l'afficher. */
    static void ask(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        byName = false;
        asked = id;
        askedAt = System.currentTimeMillis();
        mc.player.connection.sendCommand(COMMAND);
    }

    static void tick() {
        if (travel == null) return;
        Screen screen = travel;
        travel = null;
        go(screen, target);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onOpen(ScreenEvent.Opening event) {
        if (!is(event.getNewScreen()) || broken) return;
        shown = event.getNewScreen();
        String id = asked;
        asked = null;
        try {
            npcs = read(shown);
            arrange();
            // Une réponse trop tardive n'emmène plus le joueur : il est peut-être passé à autre chose.
            if (id == null || System.currentTimeMillis() - askedAt > 5000) return;
            target = byName ? named(id) : find(id);
            if (target == null) {
                Minecraft.getInstance().gui.setOverlayMessage(Ui.text(L.t("This NPC is not on the map any more", "Ce PNJ n'est plus sur la carte")), false);
                return;
            }
            // Au prochain tick : changer d'écran pendant cet événement mélangerait les deux.
            travel = shown;
            event.setCanceled(true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    // ------------------------------------------------------------------ dessin et clics

    /** Places du bandeau du bas, entre son nuage et le bord droit. */
    private static void arrange() {
        List<Cell> list = new ArrayList<>();
        recentX = -1;
        if (shown != null) {
            int x = 66, y = shown.height - 25, end = shown.width - 20;
            for (String id : Settings.get().npcFavorites) {
                Npc npc = find(id);
                if (npc == null || x + CELL > end) continue;
                list.add(new Cell(npc, x, y, true));
                x += CELL;
            }
            if (list.isEmpty()) x += Ui.width(hint()) + 4;
            int first = x + 24;
            x = first;
            for (String id : Settings.get().npcRecent) {
                Npc npc = find(id);
                if (npc == null || favorite(npc) || x + CELL > end) continue;
                list.add(new Cell(npc, x, y, false));
                x += CELL;
            }
            if (x > first) recentX = first - 14;
        }
        cells = list;
    }

    private static String hint() {
        return L.t("Your favorites: click a star", "Tes favoris : clique une étoile");
    }

    private static boolean on(Screen screen) {
        return !broken && Settings.get().lobbyMapExtras && is(screen);
    }

    private static Npc asking(Screen screen) throws ReflectiveOperationException {
        Object pin = (boolean) get(screen, "confirmando") ? get(screen, "escolhido") : null;
        return pin == null ? null : npc(pin);
    }

    /** Les deux boutons sous la question du serveur : 0 favori, 1 roue. */
    private static Box under(Screen screen, int i) throws ReflectiveOperationException {
        Box question = box(call(screen, "caixaDaPergunta"));
        int w = (question.w - 4) / 2;
        return new Box(question.x + i * (w + 4), question.y + question.h + 4, w, 18);
    }

    /** Étoile d'une ligne de la liste. */
    private static Box starAt(Box list, int y, boolean bar) {
        return new Box(list.x + list.w - (bar ? 7 : 0) - 26, y + 12, 9, 9);
    }

    private static boolean bar(Box list, int rows) {
        return rows * ROW > list.h;
    }

    private static Box list(Screen screen) throws ReflectiveOperationException {
        return (boolean) get(screen, "comLista") ? box(call(get(screen, "layout"), "lista")) : new Box(0, 0, 0, 0);
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (on(event.getScreen())) arrange();
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!on(screen)) return;
        double mx = event.getMouseX(), my = event.getMouseY();
        try {
            Npc asking = asking(screen);
            if (asking != null) {
                for (int i = 0; i < 2; i++) {
                    if (!under(screen, i).has(mx, my)) continue;
                    if (i == 0) star(asking);
                    else turnWheel(asking);
                    event.setCanceled(true);
                }
                return;
            }
            for (Cell cell : cells) {
                if (!new Box(cell.x, cell.y, CELL, CELL).has(mx, my)) continue;
                event.setCanceled(true);
                if (event.getButton() == 1) star(cell.npc);
                else if (event.getButton() == 0) {
                    Sfx.click();
                    go(screen, cell.npc);
                }
                return;
            }
            Box list = list(screen);
            if (event.getButton() != 0 || !list.has(mx, my)) return;
            List<?> rows = (List<?>) get(screen, "vistos");
            int scroll = (int) Math.round((double) get(screen, "rolagem")), row = (int) (my - list.y + scroll) / ROW;
            if (row >= rows.size() || !starAt(list, list.y + row * ROW - scroll, bar(list, rows.size())).has(mx, my)) return;
            star(npc(rows.get(row)));
            event.setCanceled(true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!on(screen)) return;
        GuiGraphics g = event.getGuiGraphics();
        int mx = event.getMouseX(), my = event.getMouseY();
        try {
            Npc asking = asking(screen);
            strip(g, screen, asking == null ? mx : -1, my);
            if (asking == null) stars(g, screen, mx, my);
            else {
                g.pose().pushPose();
                // Au-dessus de la question, dessinée à 300.
                g.pose().translate(0, 0, 320);
                int wheel = wheel(asking);
                String[] labels = {favorite(asking) ? L.t("Remove from favorites", "Retirer des favoris") : L.t("Add to favorites", "Ajouter aux favoris"),
                        wheel > 0 ? L.t("Remove from wheel %s", "Retirer de la roue %s").formatted(wheel) : L.t("Add to the wheel", "Ajouter à la roue")};
                for (int i = 0; i < 2; i++) {
                    Box b = under(screen, i);
                    boolean hover = b.has(mx, my), on = i == 0 ? favorite(asking) : wheel > 0;
                    Market.box(g, b.x, b.y, b.w, b.h, hover ? Market.HOVER : Market.PANEL, hover || on ? Market.GOLD : Market.LINE);
                    if (i == 0) star(g, b.x + 5, b.y + 4, on ? Market.GOLD : Market.DIM);
                    Market.center(g, labels[i], b.x + b.w / 2 + (i == 0 ? 7 : 0), b.y + 5, b.w - (i == 0 ? 24 : 10), Market.TEXT);
                }
                g.pose().popPose();
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private static void strip(GuiGraphics g, Screen screen, int mx, int my) {
        int y = screen.height - 25;
        star(g, 51, y + 4, 0xFFFFFFFF);
        boolean none = true;
        for (Cell cell : cells) none &= !cell.favorite;
        if (none) Ui.draw(g, hint(), 66, y + 4, Ui.TEXT);
        if (recentX >= 0) clock(g, recentX, y + 4);
        for (Cell cell : cells) {
            boolean hover = new Box(cell.x, cell.y, CELL, CELL).has(mx, my);
            Ui.drawIcon(g, FACES + cell.npc.face + ".png", cell.x, cell.y - (hover ? 1 : 0));
        }
        for (Cell cell : cells) {
            if (!new Box(cell.x, cell.y, CELL, CELL).has(mx, my)) continue;
            g.renderComponentTooltip(Ui.font(), List.of(Ui.text(cell.npc.name), Ui.text(cell.favorite
                    ? L.t("Click: teleport. Right click: remove.", "Clic : téléportation. Clic droit : retirer.")
                    : L.t("Click: teleport. Right click: favorite.", "Clic : téléportation. Clic droit : favori."))), mx, my);
        }
    }

    private static void stars(GuiGraphics g, Screen screen, int mx, int my) throws ReflectiveOperationException {
        Box list = list(screen);
        if (list.h <= 0) return;
        List<?> rows = (List<?>) get(screen, "vistos");
        int scroll = (int) Math.round((double) get(screen, "rolagem"));
        boolean bar = bar(list, rows.size());
        g.enableScissor(list.x, list.y, list.x + list.w, list.y + list.h);
        for (int i = scroll / ROW; i < rows.size(); i++) {
            int y = list.y + i * ROW - scroll;
            if (y >= list.y + list.h) break;
            boolean hover = list.has(mx, my) && my >= y && my < y + ROW - 1, on = favorite(npc(rows.get(i)));
            Box b = starAt(list, y, bar);
            star(g, b.x, b.y, on || b.has(mx, my) ? 0xFFFC9C00 : hover ? 0xFFA99D8A : 0xFF4A443A);
        }
        g.disableScissor();
    }

    private static void star(GuiGraphics g, int x, int y, int color) {
        Ui.sprite(g, STAR, x, y, color);
    }

    /** Petite horloge : les derniers visités. */
    private static void clock(GuiGraphics g, int x, int y) {
        g.renderOutline(x, y, 9, 9, 0xFFFFFFFF);
        g.fill(x + 4, y + 2, x + 5, y + 5, 0xFFFFFFFF);
        g.fill(x + 4, y + 4, x + 7, y + 5, 0xFFFFFFFF);
    }
}
