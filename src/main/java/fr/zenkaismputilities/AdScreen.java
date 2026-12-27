package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;

/** Annonces du serveur dans le chat : un interrupteur par type. */
public final class AdScreen extends ZScreen {
    private static final int TOP = 44, ROW = 18;

    /** Un titre de groupe, ou une ou deux annonces côte à côte. */
    private record Line(String title, AdLogic.Ad first, AdLogic.Ad second) {}

    private final Screen parent;
    private final List<Line> lines = new ArrayList<>();
    private int left, wide, rows, scroll;

    public AdScreen(Screen parent) {
        super(L.t("Server announcements", "Annonces du serveur"));
        this.parent = parent;
    }

    /** Un conseil garde le titre que le serveur affiche ; les autres sont décrits. */
    static String name(AdLogic.Ad ad) {
        if (ad.tip()) return ad.title();
        return switch (ad.id()) {
            case "dungeon" -> L.t("Dungeon opened", "Donjon ouvert");
            case "market" -> L.t("Item on the market", "Objet sur le marché");
            case "dragonball" -> L.t("Dragon Ball spawned", "Dragon Ball apparue");
            case "shenron" -> L.t("Shenron summoned", "Shenron invoqué");
            case "rift" -> L.t("Time rift open", "Timerift ouverte");
            case "cleared" -> L.t("Ground items cleared", "Objets au sol effacés");
            case "restart" -> L.t("Server restart", "Redémarrage du serveur");
            case "battlepass" -> L.t("Battle pass season", "Saison du battle pass");
            case "crate" -> L.t("Crate openings", "Ouvertures de caisses");
            case "spin" -> L.t("Spin wins", "Gains au Spin");
            case "limit" -> L.t("Limits broken", "Limites brisées");
            case "rebirth" -> L.t("Rebirths", "Rebirths");
            case "legendary" -> L.t("Legendary players", "Joueurs légendaires");
            case "trophy" -> L.t("Trophies earned", "Trophées gagnés");
            case "death" -> L.t("Player deaths", "Morts de joueurs");
            case "summon" -> L.t("Boss summoned", "Boss invoqué");
            case "bossdown" -> L.t("Boss defeated", "Boss vaincu");
            case "planet" -> L.t("Planet destroyed", "Planète détruite");
            case "invasion" -> L.t("Invasion", "Invasion");
            case "record" -> L.t("Dungeon records", "Records de donjon");
            default -> L.t("Community bonuses", "Bonus de communauté");
        };
    }

    /** Valeur du bouton qui ouvre cet écran. */
    static String count() {
        return L.t("%s hidden", "%s masquées").formatted(Settings.get().hiddenAds.size());
    }

    private void group(String title, boolean tips) {
        lines.add(new Line(title, null, null));
        List<AdLogic.Ad> ads = AdLogic.ALL.stream().filter(ad -> ad.tip() == tips).toList();
        for (int i = 0; i < ads.size(); i += 2) lines.add(new Line(null, ads.get(i), i + 1 < ads.size() ? ads.get(i + 1) : null));
    }

    private void toggle(AdLogic.Ad ad, int x, int y, int w) {
        List<String> hidden = Settings.get().hiddenAds;
        boolean shown = !hidden.contains(ad.id());
        addRenderableWidget(new Ui.Toggle(x, y, w, name(ad), shown, () -> {
            if (shown) hidden.add(ad.id());
            else hidden.remove(ad.id());
            rebuildWidgets();
        }).tip(ad.sample()));
    }

    @Override
    protected void init() {
        lines.clear();
        group(L.t("Events and players", "Événements et joueurs"), false);
        group(L.t("Server tips", "Conseils du serveur"), true);
        wide = Math.min(400, width - 8);
        left = (width - wide) / 2;
        rows = Math.max(1, (height - TOP - 32) / ROW);
        scroll = Math.max(0, Math.min(scroll, lines.size() - rows));
        int half = (wide - 30) / 2;
        for (int i = 0; i < rows && i + scroll < lines.size(); i++) {
            Line line = lines.get(i + scroll);
            int y = TOP + i * ROW;
            if (line.title() != null) {
                addRenderableOnly((g, mouseX, mouseY, partialTick) -> Ui.section(g, line.title(), left + 10, y, wide - 26));
                continue;
            }
            toggle(line.first(), left + 10, y, half);
            if (line.second() != null) toggle(line.second(), left + 14 + half, y, half);
        }
        addRenderableWidget(new Ui.Btn(width / 2 - 60, height - 26, 120, L.t("Back", "Retour"), "", this::onClose));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY);
        rebuildWidgets();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, 2, wide, height - 4);
        Ui.banner(g, width / 2, 7, 220, L.t("Server announcements", "Annonces du serveur"));
        Ui.center(g, L.t("OFF hides this message from your chat. Hover to see an example.",
                "NON cache ce message de ton chat. Survole pour voir un exemple."), width / 2, 30, wide - 20, Ui.LABEL);
        Ui.scrollbar(g, left + wide - 9, TOP, rows * ROW, scroll * ROW, (lines.size() - rows) * ROW);
    }
}
