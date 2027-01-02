package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.ui.ZScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/**
 * "Use a ticket?" or "Go in without Senzu Beans?", or both at once. Large window in the middle. Nothing goes without a click on Yes, which
 * stays blocked for the first second.
 */
public final class TicketScreen extends ZScreen {
    private static final int W = 320, H = 168;
    /** The player has just clicked: their double click must not spend anything. */
    private static final long SHIELD_MS = 400, YES_MS = 1_500;

    private final long opened = System.currentTimeMillis();
    private final Screen menu;
    private final String rift;
    private final boolean spends;
    private final int tickets, beans;
    private final Runnable yes;
    private int x, y;

    /** spends: a ticket is at stake. beans: how many are left when that is too few, -1 otherwise. */
    TicketScreen(Screen menu, String rift, boolean spends, int tickets, int beans, Runnable yes) {
        super(spends ? L.t("Use a ticket?") : L.t("Not enough Senzu Beans!"));
        this.spends = spends;
        this.beans = beans;
        this.menu = menu;
        this.rift = rift;
        this.tickets = tickets;
        this.yes = yes;
    }

    private long left() {
        return YES_MS - (System.currentTimeMillis() - opened);
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        x = (width - W) / 2;
        y = (height - H) / 2;
        int half = (W - 28) / 2;
        addRenderableWidget(new Market.Button(x + 10, y + 100, half, 28, () -> spends ? L.t("No, keep my ticket") : L.t("No, go back"),
                this::onClose).look(Market.Look.GOLD));
        addRenderableWidget(new Market.Button(x + 18 + half, y + 100, half, 28, () -> left() > 0 ? L.t("Read first...")
                : spends ? L.t("Yes, use 1 ticket") : L.t("Go in anyway"), () -> {
            minecraft.setScreen(null);
            yes.run();
        }).look(Market.Look.RED).usable(() -> left() <= 0));
        if (!spends) addRenderableWidget(new Market.Button(x + 10, y + H - 26, W - 20, 16, () -> L.t("Do not check my Senzu Beans anymore"),
                () -> s.travel.senzuAsk = !s.travel.senzuAsk).check().lit(() -> !s.travel.senzuAsk).tip(L.t(
                "You will go in without this question. To bring it back, or to change the number: search senzu in the mod menu.")));
        else addRenderableWidget(new Market.Button(x + 10, y + H - 26, W - 20, 16, () -> L.t("Do not ask for tickets anymore"),
                () -> s.travel.riftTicketAsk = !s.travel.riftTicketAsk).check().lit(() -> !s.travel.riftTicketAsk).tip(L.t(
                "One click will then use a ticket, as on the server. To bring this window back: search ticket in the mod menu.")));
    }

    /** No or Escape: back to the list of time rifts. */
    @Override
    public void onClose() {
        minecraft.setScreen(menu);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return System.currentTimeMillis() - opened < SHIELD_MS || super.mouseClicked(mouseX, mouseY, button);
    }

    /** Enter and Space would confirm the button chosen with the keyboard: a ticket requires a real click. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) return true;
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xC0000000);
        g.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xFFB8402E);
        Market.box(g, x, y, W, H, Market.PANEL, Market.GOLD);
        g.pose().pushPose();
        g.pose().translate(x + W / 2f, y + 24, 0);
        g.pose().scale(2f, 2f, 1f);
        Market.center(g, getTitle().getString(), 0, -6, (W - 20) / 2, Market.GOLD_LIGHT);
        g.pose().popPose();
        if (!rift.isEmpty()) Market.center(g, rift, x + W / 2, y + 42, W - 20, Market.TEXT);
        String few = beans < 0 ? "" : beans == 0 ? L.t("You have no Senzu Bean on you.") : beans == 1 ? L.t("You only have 1 Senzu Bean on you.")
                : L.t("You only have %s Senzu Beans on you.").formatted(beans);
        if (!spends) {
            Market.center(g, few, x + W / 2, y + 60, W - 20, Market.RED);
            Market.center(g, L.t("You asked to be told below %s.").formatted(Settings.get().travel.senzuMin), x + W / 2, y + 76, W - 20, Market.SOFT);
        } else {
            Market.center(g, L.t("You already cleared this time rift. Going back in costs 1 ticket."),
                    x + W / 2, y + 56, W - 20, beans < 0 ? Market.RED : Market.TEXT);
            if (beans >= 0) Market.center(g, few, x + W / 2, y + 84, W - 20, Market.RED);
        }
        if (spends && tickets > 0) Market.center(g, L.t("Tickets: %s now, %s after.").formatted(tickets, tickets - 1),
                x + W / 2, y + 70, W - 20, Market.SOFT);
        g.fill(x + 10, y + 134, x + W - 10, y + 135, Market.LINE);
    }
}
