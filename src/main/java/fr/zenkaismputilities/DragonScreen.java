package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/** Dragon balls apparues, de la plus proche à la plus loin, et le repos des dragons. À côté des planètes, même style. */
public final class DragonScreen extends ZScreen {
    private static final int HEAD = 20, FOOT = 24, SIDE = 146, ROW = 24;

    private record Line(DragonBalls.Ball ball, String name, String where, double far) {}

    private final List<Line> lines = new ArrayList<>();
    private DragonBalls.Ball picked;
    private int x, y, w, h, listX, listY, listW, listH, version = -1, ticks;
    private float scroll;

    public DragonScreen() {
        super("Dragon Balls");
        DragonBalls.ask();
    }

    private Market.Button button(int bx, int by, int bw, Supplier<String> label, Runnable action) {
        return addRenderableWidget(new Market.Button(bx, by, bw, 16, label, () -> {
            setFocused(null);
            action.run();
        }));
    }

    @Override
    protected void init() {
        w = Math.min(460, width - 16);
        h = Math.min(295, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        int top = y + HEAD + 4, chip = (w - 16 - 10) / 8;
        listX = x + 8;
        listW = w - 16 - SIDE - 6;
        listY = top + 20;
        listH = y + h - FOOT - 4 - listY;
        String[] views = PlanetScreen.views();
        for (int i = 0; i < views.length; i++) {
            int which = i;
            button(listX + i * chip, top, chip, () -> views[which], () -> {
                if (which < 3) open(new PlanetScreen(which));
            }).lit(() -> which == 3);
        }
        Settings s = Settings.get();
        button(x + w - 8 - 2 * chip, top, 2 * chip, () -> DragonBalls.asking() ? L.t("Asking...", "Demande...") : L.t("Refresh", "Actualiser"), DragonBalls::ask);
        button(x + w - 8 - 16, y + 3, 16, () -> L.t("Close", "Fermer"), this::onClose).cross();
        int by = y + h - FOOT + 4;
        button(x + w - 8 - 110, by, 110, () -> L.t("Tracking: %s", "Flèche : %s").formatted(ConfigScreen.onOff(s.dragonTrack)), () -> {
            if (s.dragonTrack) DragonBalls.stop();
            else DragonBalls.start();
        }).check().lit(() -> s.dragonTrack).tip(L.t("An arrow at the top of the screen points to the closest one, then to the next once it is taken. The list is asked again every 2 minutes.",
                "Une flèche en haut de l'écran montre la plus proche, puis la suivante une fois prise. La liste est redemandée toutes les 2 minutes."));
        button(x + w - 8 - 110 - 58, by, 54, () -> L.t("Back", "Retour"), () -> open(new ToolsScreen()));
        button(x + 8, by, 110, () -> L.t("Alert: %s", "Alerte : %s").formatted(ConfigScreen.onOff(s.dragonAlert)), () -> s.dragonAlert = !s.dragonAlert)
                .check().lit(() -> s.dragonAlert).tip(L.t("A sound and a message when a dragon can be summoned again.", "Un son et un message quand un dragon peut être invoqué de nouveau."));
        button(x + w - 8 - SIDE + 6, y + h - FOOT - 4 - 20, SIDE - 12, this::trip, () -> {
            if (picked == null || DragonBalls.trip(picked) == null) return;
            DragonBalls.go(picked);
            onClose();
        }).tip(L.t("Takes you to your home closest to it, then the arrow does the rest. A home counts once you have been there with the mod. Without one: /rtp.",
                "T'emmène au home le plus proche d'elle, puis la flèche fait le reste. Un home compte dès que tu y es allé avec le mod. Sans home : /rtp."));
        compute();
    }

    private String trip() {
        if (picked == null) return L.t("Choose a ball", "Choisis une boule");
        String command = DragonBalls.trip(picked);
        return command == null ? L.t("No closer point", "Rien de plus proche") : L.t("Go: %s", "Y aller : %s").formatted("/" + command);
    }

    private void compute() {
        version = DragonBalls.version();
        lines.clear();
        for (DragonBalls.Ball ball : DragonBalls.balls()) lines.add(new Line(ball, DragonBalls.name(ball), ball.place() + "  " + ball.x() + " " + ball.y() + " " + ball.z(), DragonBalls.far(ball)));
        lines.sort(Comparator.comparingDouble(Line::far));
        if (picked != null && lines.stream().noneMatch(line -> line.ball().same(picked))) picked = null;
        if (picked == null && !lines.isEmpty()) picked = lines.get(0).ball();
        scroll = Math.max(0, Math.min(scroll, max()));
    }

    @Override
    public void tick() {
        if (version != DragonBalls.version() || ++ticks % 20 == 0) compute();
    }

    private int max() {
        return Math.max(0, lines.size() * ROW - 2 - listH);
    }

    private int lineAt(double mx, double my) {
        if (mx < listX || mx >= listX + listW - 8 || my < listY || my >= listY + listH) return -1;
        int i = (int) (my - listY + scroll) / ROW;
        return i < lines.size() ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        int i = button == 0 ? lineAt(mx, my) : -1;
        if (i < 0) return false;
        Sfx.click();
        // Un clic la choisit ; avec le suivi, la flèche passe aussitôt sur elle.
        picked = lines.get(i).ball();
        if (Settings.get().dragonTrack) DragonBalls.follow(picked);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(max(), scroll - (float) scrollY * ROW));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, "Dragon Balls");
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        String text = !DragonBalls.known ? L.t("Asking the server for the list...", "Demande de la liste au serveur...")
                : DragonBalls.here ? L.t("In the world right now: %s", "Dans le monde en ce moment : %s").formatted(lines.size())
                : L.t("You are not in the Dragon Ball world: /rtp takes you there", "Tu n'es pas dans le monde des Dragon Balls : /rtp t'y emmène");
        int room = w - 44;
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, DragonBalls.known && !DragonBalls.here ? Market.GOLD : Market.SOFT);

        if (lines.isEmpty()) Market.center(g, DragonBalls.known ? L.t("No Dragon Ball in the world right now", "Aucune Dragon Ball dans le monde pour l'instant")
                : L.t("The list only exists on ZenkaiSMP", "La liste n'existe que sur ZenkaiSMP"), listX + listW / 2, listY + listH / 2 - 4, listW - 10, Market.DIM);
        int hover = lineAt(mouseX, mouseY);
        g.enableScissor(listX, listY, listX + listW, listY + listH);
        for (int i = (int) scroll / ROW; i < lines.size() && i * ROW - scroll < listH; i++) line(g, lines.get(i), listY + i * ROW - Math.round(scroll), i == hover);
        g.disableScissor();
        Ui.scrollbar(g, listX + listW - 5, listY, listH, Math.round(scroll), max());
        side(g, x + w - 8 - SIDE, listY);
    }

    private void line(GuiGraphics g, Line line, int top, boolean hover) {
        boolean on = line.ball().same(picked), aimed = Settings.get().dragonTrack && line.ball().same(DragonBalls.target());
        int wide = listW - 8;
        Market.box(g, listX, top, wide, ROW - 2, on ? Market.PICKED : hover ? Market.HOVER : Market.CARD, on ? Market.GOLD : hover ? Market.DIM : Market.LINE);
        g.renderItem(Ui.icon(line.ball().icon()), listX + 4, top + 3);
        String far = line.far() == Double.POSITIVE_INFINITY ? L.t("Elsewhere", "Ailleurs") : DragonLogic.metres(line.far());
        int right = Ui.width(far) + 8, room = wide - 28 - right;
        Market.center(g, line.name(), listX + 26 + Math.min(room, Ui.width(line.name())) / 2, top + 2, room, aimed ? Market.GOLD : Market.TEXT);
        Market.center(g, line.where(), listX + 26 + Math.min(room, Ui.width(line.where())) / 2, top + 12, room, Market.DIM);
        Market.draw(g, far, listX + wide - right + 2, top + 7, aimed ? Market.GOLD : Market.SOFT);
    }

    /** Les délais : prochaine invocation de chaque dragon, prochaines boules, vœu de Makai. */
    private void side(GuiGraphics g, int sx, int top) {
        int bottom = y + h - FOOT - 4, bx = sx + 6, bw = SIDE - 12, line = top + 8;
        Market.box(g, sx, top, SIDE, bottom - top, Market.PANEL, Market.LINE);
        g.fill(sx + 1, top, sx + SIDE - 1, top + 2, Market.GOLD);
        Market.center(g, L.t("Next summon", "Prochaine invocation"), sx + SIDE / 2, line, bw, Market.TEXT);
        long now = System.currentTimeMillis();
        Map<String, Long> rests = new TreeMap<>(Settings.get().dragonRest);
        rests.putIfAbsent("shenron", 0L);
        line += 14;
        for (Map.Entry<String, Long> rest : rests.entrySet()) {
            wait(g, DragonBalls.dragon(rest.getKey()), rest.getValue() - now, bx, line, bw);
            line += 12;
        }
        if (DragonBalls.known) {
            wait(g, L.t("Makai wish", "Vœu de Makai"), DragonBalls.wish - now, bx, line, bw);
            line += 16;
            g.fill(bx, line - 4, bx + bw, line - 3, Market.LINE);
            if (DragonBalls.next > now) Market.pair(g, L.t("New balls in", "Nouvelles dans"), DragonLogic.clock(DragonBalls.next - now), bx, line + 2, bw, Market.SOFT);
        }
        line += 20;
        for (String part : new String[]{L.t("The rest of a dragon is read when a summon is announced in the chat.", "Le repos d'un dragon se lit quand une invocation est annoncée dans le chat.")}) {
            for (var row : Ui.split(part, bw)) {
                if (line + 34 > bottom) return;
                Ui.draw(g, row, bx, line, Market.DIM);
                line += 10;
            }
        }
    }

    private static void wait(GuiGraphics g, String name, long left, int bx, int line, int bw) {
        Market.pair(g, name, left > 0 ? DragonLogic.clock(left) : L.t("Ready", "Prêt"), bx, line, bw, left > 0 ? Market.GOLD : Market.GREEN);
    }
}
