package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.camera.PhotoScreen;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.ui.Mannequin;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/** The emotes menu: the character shows the emote under the mouse, a click launches it. */
public final class EmoteMenu extends ZScreen {
    private static final int H = 226, CARD_H = 26, GAP = 4, ROWS = 5, COLUMNS = 3, SIDE = 104, LIST = 52;
    /** Tab: our emotes, the poses of the server, its attacks, the pose held at rest. */
    private static final int OURS = 0, SERVER = 1, ATTACKS = 2, STANCE = 3;
    private static int page;

    private List<Emote> shown = List.of();
    private int left, top, w, cardW, scroll;
    /** No character on a window that is too narrow. */
    private boolean side, leaving;
    private Emote tried;
    private long triedSince;

    public EmoteMenu() {
        super(L.t("Emotes"));
    }

    /** Opened on the choice of the base pose. */
    public static EmoteMenu stances() {
        page = STANCE;
        return new EmoteMenu();
    }

    @Override
    protected void init() {
        side = width >= 474;
        w = side ? 470 : Math.min(360, width - 4);
        int room = w - 24 - (side ? SIDE + 8 : 0);
        cardW = (room - GAP * (COLUMNS - 1)) / COLUMNS;
        left = (width - w) / 2;
        top = Math.max(2, (height - H) / 2);
        shown = page == STANCE ? stanceList() : EmoteList.all().stream().filter(emote -> page(emote) == page && emote.known()).toList();
        clamp();
        int tab = (room - GAP * 3) / 4, half = (room - GAP) / 2;
        addRenderableWidget(new Ui.Btn(left + 12, top + 28, tab, L.t("Emotes"), "", () -> tab(OURS)).lit(page == OURS));
        addRenderableWidget(new Ui.Btn(left + 12 + tab + GAP, top + 28, tab, L.t("Server"), "", () -> tab(SERVER)).lit(page == SERVER)
                .tip(L.t("Animations of the server, as images only: no TP, no ki, no effect.")));
        addRenderableWidget(new Ui.Btn(left + 12 + (tab + GAP) * 2, top + 28, tab, L.t("Attacks"), "", () -> tab(ATTACKS)).lit(page == ATTACKS)
                .tip(L.t("Attacks of the server, as images only: nobody is hit and nothing is sent. They open photo mode.")));
        addRenderableWidget(new Ui.Btn(left + 12 + (tab + GAP) * 3, top + 28, tab, L.t("Base pose"), "", () -> tab(STANCE)).lit(page == STANCE)
                .tip(L.t("How you stand when you do nothing. It works in flight too. It stops as soon as you move or fight, and comes back by itself.")));
        addRenderableWidget(new Ui.Btn(left + 12, top + H - 22, half, L.t("Stop the emote"), "", EmotePlay::stop));
        addRenderableWidget(new Ui.Btn(left + 12 + half + GAP, top + H - 22, half, L.t("Back"), "", this::onClose));
    }

    private static int page(Emote emote) {
        return emote.attack() ? ATTACKS : emote.server() != null ? SERVER : OURS;
    }

    /** The normal pose first, as null. */
    private static List<Emote> stanceList() {
        List<Emote> list = new ArrayList<>();
        list.add(null);
        for (Emote emote : EmoteList.stances()) if (emote.known()) list.add(emote);
        return list;
    }

    private void tab(int wanted) {
        page = wanted;
        scroll = 0;
        tried = null;
        rebuildWidgets();
    }

    private int rows() {
        return (shown.size() + COLUMNS - 1) / COLUMNS;
    }

    private void clamp() {
        scroll = Math.max(0, Math.min(scroll, rows() - ROWS));
    }

    private int cardX(int i) {
        return left + 12 + i % COLUMNS * (cardW + GAP);
    }

    private int cardY(int i) {
        return top + LIST + (i / COLUMNS - scroll) * (CARD_H + GAP);
    }

    private int last() {
        return Math.min(shown.size(), (scroll + ROWS) * COLUMNS);
    }

    private int at(double mx, double my) {
        for (int i = scroll * COLUMNS; i < last(); i++)
            if (mx >= cardX(i) && mx < cardX(i) + cardW && my >= cardY(i) && my < cardY(i) + CARD_H) return i;
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int i = button == 0 ? at(mx, my) : -1;
        if (i < 0) return false;
        Sfx.click();
        Emote emote = shown.get(i);
        if (page == STANCE) {
            Stance.choose(emote);
            return true;
        }
        onClose();
        EmotePlay.launch(emote);
        // The panel of photo mode was made before the emote: it must say its name.
        if (minecraft.screen != null) minecraft.screen.resize(minecraft, minecraft.screen.width, minecraft.screen.height);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        clamp();
        return true;
    }

    @Override
    public void tick() {
        // Attacked: control is given back right away.
        if (minecraft.player != null && (minecraft.player.hurtTime > 0 || minecraft.player.isDeadOrDying())) minecraft.setScreen(null);
    }

    @Override
    public void onClose() {
        leaving = true;
        minecraft.setScreen(PhotoMode.active() ? new PhotoScreen() : null);
    }

    @Override
    public void removed() {
        super.removed();
        // A server menu, a death: the photo mode waiting behind closes too.
        if (!leaving) PhotoMode.stop();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, w, H);
        Ui.banner(g, width / 2, top + 7, w - 40, L.t("Emotes"));
        int over = at(mouseX, mouseY);
        for (int i = scroll * COLUMNS; i < last(); i++) {
            Emote emote = shown.get(i);
            int x = cardX(i), y = cardY(i);
            boolean chosen = page == STANCE && emote == Stance.chosen();
            Ui.card(g, x, y, cardW, CARD_H, i == over || chosen);
            Ui.drawIcon(g, emote == null ? "minecraft:armor_stand" : emote.icon(), x + 5, y + 5);
            Ui.fit(g, emote == null ? L.t("Normal") : emote.name().get(), x + 25, y + 9, cardW - 29, chosen ? Ui.ORANGE_LIGHT : Ui.TEXT);
        }
        int track = ROWS * (CARD_H + GAP) - GAP;
        Ui.scrollbar(g, left + 12 + COLUMNS * (cardW + GAP) - GAP + 2, top + LIST, track, scroll, Math.max(0, rows() - ROWS));
        if (over >= 0 && shown.get(over) != tried) {
            tried = shown.get(over);
            triedSince = System.nanoTime();
        }
        if (side) character(g, left + w - 12 - SIDE, top + 28, H - 40, partialTick);
    }

    private void character(GuiGraphics g, int x, int y, int tall, float partialTick) {
        g.fill(x, y, x + SIDE, y + tall, 0x90000000);
        if (tried != null) {
            double time = (System.nanoTime() - triedSince) / 1e9;
            // An emote that does not loop is shown again after a short rest.
            if (!tried.loop()) time %= tried.length() + 0.6;
            EmotePose.tried(tried, time);
        }
        g.enableScissor(x, y, x + SIDE, y + tall);
        try {
            Mannequin.draw(g, x + SIDE / 2, y + tall - 42, 56, tried != null && tried.attack() ? 35 : 15, null, partialTick);
        } finally {
            EmotePose.tried(null, 0);
            g.disableScissor();
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        Ui.center(g, tried == null ? L.t("Point at an emote") : tried.name().get(), x + SIDE / 2, y + tall - 24, SIDE - 8, Ui.TEXT);
        Ui.center(g, tried == null ? "" : "/zmpuemote " + tried.key(), x + SIDE / 2, y + tall - 12, SIDE - 8, Ui.SECTION);
        g.pose().popPose();
    }
}
