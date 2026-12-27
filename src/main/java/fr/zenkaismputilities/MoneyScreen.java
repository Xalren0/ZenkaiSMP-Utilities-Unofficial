package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;

/** « Le Money Tournament est prêt : y aller ? » Petit panneau au milieu, le jeu reste visible derrière. */
final class MoneyScreen extends ZScreen {
    private static final int W = 230, H = 98;
    /** Le joueur cliquait peut-être déjà : ses premiers clics ne comptent pas. */
    private static final long SHIELD_MS = 350;

    private final long opened = System.currentTimeMillis();
    private int x, y;

    MoneyScreen() {
        super("Money Tournament");
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        x = (width - W) / 2;
        // Sous la grande annonce, qui s'affiche au même moment en haut de l'écran.
        y = Math.min(height - H - 4, Math.max((height - H) / 2, height / 8 + 95));
        addRenderableWidget(new Market.Button(x + W - 20, y + 4, 16, 16, () -> L.t("Close", "Fermer"), this::onClose).cross());
        int half = (W - 20) / 2;
        addRenderableWidget(new Market.Button(x + 8, y + 40, half, 20, () -> L.t("Teleport me", "Me téléporter"), () -> {
            onClose();
            MoneyTrip.go();
        }).look(Market.Look.GOLD).icon("minecraft:ender_pearl").tip(L.t("Goes to its NPC on the lobby map. Your keys are held until you arrive.",
                "Va à son PNJ de la carte du lobby. Tes touches sont bloquées jusqu'à l'arrivée.")));
        addRenderableWidget(new Market.Button(x + 12 + half, y + 40, half, 20, () -> L.t("Close", "Fermer"), this::onClose));
        addRenderableWidget(new Market.Button(x + 8, y + 74, half, 16, () -> L.t("Never ask again", "Ne plus demander"), () -> s.fightPopup = !s.fightPopup)
                .check().lit(() -> !s.fightPopup).tip(L.t("This window no longer opens. To bring it back: mod menu > Favorites.",
                        "Cette fenêtre ne s'ouvre plus. Pour la remettre : menu du mod > Favoris.")));
        addRenderableWidget(new Market.Button(x + 12 + half, y + 74, half, 16, () -> L.t("Always teleport", "Toujours y aller"), () -> s.fightTravel = !s.fightTravel)
                .check().lit(() -> s.fightTravel).tip(L.t("Next time, you are teleported without this question.", "La prochaine fois, tu es téléporté sans cette question.")));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return System.currentTimeMillis() - opened < SHIELD_MS || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF000000);
        Market.box(g, x, y, W, H, Market.PANEL, Market.GOLD);
        Market.center(g, "Money Tournament", x + W / 2, y + 9, W - 50, Market.GOLD_LIGHT);
        Market.center(g, L.t("Your fight is ready. Go back to its NPC?", "Ton combat est prêt. Retourner au PNJ ?"), x + W / 2, y + 25, W - 16, Market.TEXT);
        g.fill(x + 8, y + 67, x + W - 8, y + 68, Market.LINE);
    }
}
