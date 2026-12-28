package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;

/** « La timerift Vegeta est ouverte : y aller ? » Même panneau que celui du Money Tournament (MoneyScreen). */
final class RiftScreen extends ZScreen {
    private static final int W = 230, H = 98;
    /** Le joueur cliquait peut-être déjà : ses premiers clics ne comptent pas. */
    private static final long SHIELD_MS = 350;
    /** Sans réponse, le joueur n'est pas là : la fenêtre s'en va. */
    private static final long LEAVE_MS = 30_000;

    private final long opened = System.currentTimeMillis();
    private final String names;
    private int x, y;

    RiftScreen(String names) {
        super(L.t("Time rifts", "Timerifts"));
        this.names = names;
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        x = (width - W) / 2;
        y = Math.min(height - H - 4, Math.max((height - H) / 2, height / 8 + 95));
        addRenderableWidget(new Market.Button(x + W - 20, y + 4, 16, 16, () -> L.t("Close", "Fermer"), this::onClose).cross());
        int half = (W - 20) / 2;
        addRenderableWidget(new Market.Button(x + 8, y + 40, half, 20, () -> L.t("Teleport me", "Me téléporter"), () -> {
            onClose();
            MoneyTrip.goRift();
        }).look(Market.Look.GOLD).icon("minecraft:ender_pearl").tip(L.t("Goes to the time rifts. Your keys are held until you arrive.",
                "Va aux timerifts. Tes touches sont bloquées jusqu'à l'arrivée.")));
        addRenderableWidget(new Market.Button(x + 12 + half, y + 40, half, 20, () -> L.t("Close", "Fermer"), this::onClose));
        addRenderableWidget(new Market.Button(x + 8, y + 74, W - 16, 16, () -> L.t("Never ask again", "Ne plus demander"), () -> s.riftPopup = !s.riftPopup)
                .check().lit(() -> !s.riftPopup).tip(L.t("This window no longer opens. To bring it back: search rift in the mod menu.",
                        "Cette fenêtre ne s'ouvre plus. Pour la remettre : cherche timerift dans le menu du mod.")));
    }

    @Override
    public void tick() {
        if (System.currentTimeMillis() - opened > LEAVE_MS) onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return System.currentTimeMillis() - opened < SHIELD_MS || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF000000);
        Market.box(g, x, y, W, H, Market.PANEL, Market.GOLD);
        Market.center(g, L.t("Time rift open", "Timerift ouverte"), x + W / 2, y + 9, W - 50, Market.GOLD_LIGHT);
        Market.center(g, names, x + W / 2, y + 25, W - 16, Market.TEXT);
        g.fill(x + 8, y + 67, x + W - 8, y + 68, Market.LINE);
    }
}
