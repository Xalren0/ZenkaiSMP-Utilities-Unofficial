package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import net.minecraft.client.gui.GuiGraphics;

/** "The Money Tournament is ready: go there?" Small panel in the middle, the game stays visible behind. */
final class MoneyScreen extends Popup {
    private static final int W = 230, H = 98;

    private int x, y;

    MoneyScreen() {
        super("Money Tournament");
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        x = (width - W) / 2;
        // Under the large banner, which shows up at the same time at the top of the screen.
        y = Math.min(height - H - 4, Math.max((height - H) / 2, height / 8 + 95));
        addRenderableWidget(new Market.Button(x + W - 20, y + 4, 16, 16, () -> L.t("Close"), this::onClose).cross());
        int half = (W - 20) / 2;
        addRenderableWidget(new Market.Button(x + 8, y + 40, half, 20, () -> L.t("Teleport me"), () -> {
            onClose();
            MoneyTrip.go();
        }).look(Market.Look.GOLD).icon("minecraft:ender_pearl").tip(L.t("Goes to its NPC on the lobby map. Your keys are held until you arrive.")));
        addRenderableWidget(new Market.Button(x + 12 + half, y + 40, half, 20, () -> L.t("Close"), this::onClose));
        addRenderableWidget(new Market.Button(x + 8, y + 74, half, 16, () -> L.t("Never ask again"),
                () -> s.combat.fightPopup = !s.combat.fightPopup)
                .check().lit(() -> !s.combat.fightPopup).tip(L.t("This window no longer opens. To bring it back: menu > Adventure > Tournaments and fights.")));
        addRenderableWidget(new Market.Button(x + 12 + half, y + 74, half, 16, () -> L.t("Always teleport"),
                () -> s.combat.fightTravel = !s.combat.fightTravel)
                .check().lit(() -> s.combat.fightTravel).tip(L.t("Next time, you are teleported without this question.")));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF000000);
        Market.box(g, x, y, W, H, Market.PANEL, Market.GOLD);
        Market.center(g, "Money Tournament", x + W / 2, y + 9, W - 50, Market.GOLD_LIGHT);
        Market.center(g, L.t("Your fight is ready. Go back to its NPC?"), x + W / 2, y + 25, W - 16, Market.TEXT);
        g.fill(x + 8, y + 67, x + W - 8, y + 68, Market.LINE);
    }
}
