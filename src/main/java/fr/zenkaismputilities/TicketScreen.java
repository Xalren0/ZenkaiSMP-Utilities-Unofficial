package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** « Utiliser un ticket ? » Grande fenêtre au milieu. Rien ne part sans un clic sur Oui, qui reste bloqué la première seconde. */
final class TicketScreen extends ZScreen {
    private static final int W = 320, H = 168;
    /** Le joueur vient de cliquer : son double clic ne doit rien dépenser. */
    private static final long SHIELD_MS = 400, YES_MS = 1_500;

    private final long opened = System.currentTimeMillis();
    private final Screen menu;
    private final String rift;
    private final int tickets;
    private final Runnable yes;
    private int x, y;

    TicketScreen(Screen menu, String rift, int tickets, Runnable yes) {
        super(L.t("Use a ticket?", "Utiliser un ticket ?"));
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
        addRenderableWidget(new Market.Button(x + 10, y + 100, half, 28, () -> L.t("No, keep my ticket", "Non, garder mon ticket"), this::onClose).look(Market.Look.GOLD));
        addRenderableWidget(new Market.Button(x + 18 + half, y + 100, half, 28, () -> left() > 0 ? L.t("Read first...", "Lis d'abord...")
                : L.t("Yes, use 1 ticket", "Oui, utiliser 1 ticket"), () -> {
            minecraft.setScreen(null);
            yes.run();
        }).look(Market.Look.RED).usable(() -> left() <= 0));
        addRenderableWidget(new Market.Button(x + 10, y + H - 26, W - 20, 16, () -> L.t("Do not ask for tickets anymore", "Ne plus demander pour les tickets"),
                () -> s.riftTicketAsk = !s.riftTicketAsk).check().lit(() -> !s.riftTicketAsk).tip(L.t(
                "One click will then use a ticket, as on the server. To bring this window back: search ticket in the mod menu.",
                "Un clic utilisera alors un ticket, comme sur le serveur. Pour remettre cette fenêtre : cherche ticket dans le menu du mod.")));
    }

    /** Non ou Échap : retour à la liste des timerifts. */
    @Override
    public void onClose() {
        minecraft.setScreen(menu);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return System.currentTimeMillis() - opened < SHIELD_MS || super.mouseClicked(mouseX, mouseY, button);
    }

    /** Entrée et Espace valideraient le bouton choisi au clavier : un ticket demande un vrai clic. */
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
        Market.center(g, L.t("Use a ticket?", "Utiliser un ticket ?"), 0, -6, (W - 20) / 2, Market.GOLD_LIGHT);
        g.pose().popPose();
        if (!rift.isEmpty()) Market.center(g, rift, x + W / 2, y + 42, W - 20, Market.TEXT);
        Market.center(g, L.t("You already cleared this time rift. Going back in costs 1 ticket.", "Tu as déjà terminé cette timerift. Y retourner coûte 1 ticket."),
                x + W / 2, y + 60, W - 20, Market.RED);
        if (tickets > 0) Market.center(g, L.t("Tickets: %s now, %s after.", "Tickets : %s maintenant, %s après.").formatted(tickets, tickets - 1),
                x + W / 2, y + 76, W - 20, Market.SOFT);
        g.fill(x + 10, y + 134, x + W - 10, y + 135, Market.LINE);
    }
}
