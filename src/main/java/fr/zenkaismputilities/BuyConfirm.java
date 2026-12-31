package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * « Es-tu sûr ? » avant un achat cher au marché (/ah), idée d'un joueur. La demande d'achat est arrêtée (compat/MarketBuyMixin) et ne
 * repart que sur un clic sur Oui. La fenêtre se dessine par-dessus le marché sans le fermer : fermé, le serveur n'enverrait plus ses annonces.
 * Le montant se règle dans l'en-tête du marché.
 */
public final class BuyConfirm {
    private BuyConfirm() {}

    private static final String PACK = "com.nonopichy.yggdrasilremake.client.";
    private static final int W = 230, H = 122;
    /** Un double clic sur Buy ne doit rien valider. */
    private static final long SHIELD_MS = 400;

    /** Le marché sur lequel la question est posée ; null : pas de question. */
    private static Screen asked;
    private static String id;
    private static long price, since;
    private static ItemStack item = ItemStack.EMPTY;
    private static Object seen;
    private static Market.Button yes, no;
    private static boolean passing;
    private static EditBox field;

    // ------------------------------------------------------------------ l'achat

    /** Chaque achat du marché passe par ici : vrai pour l'arrêter. */
    public static boolean holds(String listing) {
        Settings s = Settings.get();
        Screen screen = Minecraft.getInstance().screen;
        if (passing || !s.buyAsk || screen == null || !screen.getClass().getName().equals(MarketButton.MARKET)) return false;
        id = listing;
        item = ItemStack.EMPTY;
        price = -1;
        read();
        if (!BuyLogic.asks(true, price, s.buyAskFrom)) return false;
        asked = screen;
        since = System.currentTimeMillis();
        yes = new Market.Button(0, 0, (W - 28) / 2, 20, () -> L.t("Yes, buy", "Oui, acheter"), BuyConfirm::buy).look(Market.Look.RED);
        no = new Market.Button(0, 0, (W - 28) / 2, 20, () -> L.t("No", "Non"), BuyConfirm::close).look(Market.Look.GOLD);
        return true;
    }

    /** Prix et objet de l'annonce. Faux : elle n'est plus en vente. Illisible : prix à -1, et la question se pose quand même. */
    private static boolean read() {
        try {
            seen = Reflect.field(Class.forName(PACK + "market.MarketClientData"), "listings").get(null);
            for (Object listing : (List<?>) seen) {
                if (!id.equals(Reflect.call(listing, "id"))) continue;
                price = (long) Reflect.call(listing, "price");
                item = (ItemStack) Reflect.call(listing, "stack");
                return true;
            }
            return false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Market listing unreadable", e);
            return true;
        }
    }

    /** La liste a pu changer pendant la question : annonce partie, ou autre prix. */
    private static void follow() {
        try {
            if (Reflect.field(Class.forName(PACK + "market.MarketClientData"), "listings").get(null) == seen) return;
        } catch (ReflectiveOperationException | LinkageError e) {
            return;
        }
        long before = price;
        if (!read()) close();
        else if (price != before) since = System.currentTimeMillis();
    }

    private static void close() {
        asked = null;
        item = ItemStack.EMPTY;
        seen = null;
    }

    private static void buy() {
        String listing = id;
        close();
        passing = true;
        try {
            Reflect.method(Class.forName(PACK + "market.MarketClient"), "buy", String.class).invoke(null, listing);
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Market purchase not sent", e);
        } finally {
            passing = false;
        }
    }

    // ------------------------------------------------------------------ la question

    private static boolean on(ScreenEvent event) {
        return asked != null && event.getScreen() == asked;
    }

    /** Le marché reste dessiné dessous, mais sans la souris : ni survol, ni infobulle par-dessus la question. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(ScreenEvent.Render.Pre event) {
        if (asked != null && event.getScreen() != asked) close();
        if (!on(event)) return;
        follow();
        if (asked == null) return;
        event.setCanceled(true);
        event.getScreen().renderWithTooltip(event.getGuiGraphics(), -1000, -1000, event.getPartialTick());
    }

    @SubscribeEvent
    public static void after(ScreenEvent.Render.Post event) {
        if (!on(event)) return;
        GuiGraphics g = event.getGuiGraphics();
        Screen screen = event.getScreen();
        int x = (screen.width - W) / 2, y = (screen.height - H) / 2;
        g.flush();
        g.pose().pushPose();
        // Devant les objets du marché, dessinés jusqu'à 350.
        g.pose().translate(0, 0, 500);
        g.fill(0, 0, screen.width, screen.height, 0xA0000000);
        g.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xFFB8402E);
        Market.box(g, x, y, W, H, Market.PANEL, Market.GOLD);
        g.pose().pushPose();
        g.pose().translate(x + W / 2f, y + 16, 0);
        g.pose().scale(1.5f, 1.5f, 1f);
        Market.center(g, L.t("Are you sure?", "Es-tu sûr ?"), 0, -4, (int) ((W - 20) / 1.5f), Market.GOLD_LIGHT);
        g.pose().popPose();
        if (!item.isEmpty()) {
            g.renderItem(item, x + 12, y + 34);
            g.renderItemDecorations(Ui.font(), item, x + 12, y + 34);
            name(g, x + 36, y + 33, W - 48);
        }
        Market.draw(g, price < 1 ? L.t("Price: unreadable", "Prix : illisible") : L.t("Price: %s $", "Prix : %s $").formatted(SellLogic.format(price)),
                x + (item.isEmpty() ? 12 : 36), y + 45, price < 1 ? Market.RED : Market.GOLD);
        no.setPosition(x + 10, y + 66);
        yes.setPosition(x + 18 + no.getWidth(), y + 66);
        no.render(g, event.getMouseX(), event.getMouseY(), event.getPartialTick());
        yes.render(g, event.getMouseX(), event.getMouseY(), event.getPartialTick());
        g.fill(x + 10, y + 95, x + W - 10, y + 96, Market.LINE);
        Market.center(g, L.t("Asked from %s $. Change it at the top of the market.", "Demandé dès %s $. Ça se change en haut du marché.").formatted(BuyLogic.brief(Settings.get().buyAskFrom)),
                x + W / 2, y + 104, W - 16, Market.DIM);
        g.flush();
        g.pose().popPose();
    }

    /** Nom de l'objet, réduit s'il dépasse. */
    private static void name(GuiGraphics g, int x, int y, int room) {
        Component name = item.getHoverName();
        float scale = Math.min(1f, room / (float) Math.max(1, Ui.font().width(name)));
        g.pose().pushPose();
        g.pose().translate(x, y + 4, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(Ui.font(), name, 0, -4, Market.TEXT, true);
        g.pose().popPose();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!on(event)) return;
        event.setCanceled(true);
        if (System.currentTimeMillis() - since < SHIELD_MS) return;
        if (!no.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton())) yes.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDrag(ScreenEvent.MouseDragged.Pre event) {
        if (on(event)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (on(event)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onChar(ScreenEvent.CharacterTyped.Pre event) {
        if (on(event)) event.setCanceled(true);
    }

    /** Échap : non. Entrée et Espace ne valident rien, un achat demande un vrai clic. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (on(event)) {
            event.setCanceled(true);
            if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) close();
        } else if (field != null && field.isFocused() && event.getScreen().getFocused() == field
                && (event.getKeyCode() == GLFW.GLFW_KEY_ENTER || event.getKeyCode() == GLFW.GLFW_KEY_KP_ENTER)) {
            // Entrée : montant fini, le champ montre ce qui a été compris.
            event.setCanceled(true);
            event.getScreen().setFocused(null);
        }
    }

    // ------------------------------------------------------------------ le montant, dans l'en-tête du marché

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!screen.getClass().getName().equals(MarketButton.MARKET)) return;
        Settings s = Settings.get();
        int w = MarketButton.width(screen), left = MarketButton.left(screen) + 10 + Ui.width(title()) + 10, y = MarketButton.top(screen) + 5;
        // À droite : la croix, la cloche, puis l'argent du joueur.
        int free = MarketButton.left(screen) + w - 56 - Ui.width("999.99M $") - 10 - left;
        String label = L.t("Confirm from", "Confirmer dès");
        int fieldW = Math.min(56, free - 20), sure = Ui.width(label) + 22, room = free - fieldW - 4;
        if (fieldW < 36) return;
        int track = room - sure - 4 >= 44 ? Math.min(110, room - sure - 4) : room - 16 - 4 >= 44 ? Math.min(110, room - 20) : 0;
        boolean named = track > 0 ? room - track - 4 >= sure : room >= sure;
        int check = named ? sure : 16, total = check + 4 + (track > 0 ? track + 4 : 0) + fieldW, x = left + (free - total) / 2;
        String tip = L.t("Asks if you are sure before you buy a listing at this price or more. Write 100M, 1.5B or the full number. Added by %s.",
                "Demande « Es-tu sûr ? » avant d'acheter une annonce à ce prix ou plus. Écris 100M, 1.5B ou le nombre entier. Ajouté par %s.").formatted(ZenkaiSMPUtilities.NAME);
        event.addListener(new Market.Button(x, y, check, 16, () -> named ? label : "", () -> s.buyAsk = !s.buyAsk).check().lit(() -> s.buyAsk).tip(tip));
        field = Market.input(x + total - fieldW, y, fieldW, L.t("Amount", "Montant"), "100M", 24);
        field.setValue(BuyLogic.brief(s.buyAskFrom));
        field.setTooltip(Tooltip.create(Ui.text(tip)));
        field.setResponder(text -> {
            long value = SellLogic.parsePrice(text);
            field.setTextColor(value < 1 ? Market.RED : Market.TEXT);
            if (value > 0) s.buyAskFrom = value;
        });
        event.addListener(new Track(x + check + 4, y, track, field, tip));
        event.addListener(field);
    }

    /** Titre du marché, dans la langue choisie chez ZenkaiExtra. */
    private static String title() {
        try {
            return (String) Reflect.method(Class.forName(PACK + "zenkai.lang.ClientLang"), "t", String.class).invoke(null, "Player market");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return "Player market";
        }
    }

    /** Curseur par paliers, et le fond du champ. Sans largeur : seulement le fond. */
    private static final class Track extends AbstractWidget {
        private final EditBox box;
        private long shown;
        private String text = "";

        Track(int x, int y, int w, EditBox box, String tip) {
            super(x, y, w, 16, Ui.text(L.t("Amount", "Montant")));
            this.box = box;
            if (w > 0) setTooltip(Tooltip.create(Ui.text(tip)));
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            choose(mouseX);
        }

        @Override
        protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
            choose(mouseX);
        }

        private void choose(double mouseX) {
            Settings s = Settings.get();
            int index = (int) Math.round((mouseX - getX() - 4) / (getWidth() - 8) * BuyLogic.LAST);
            s.buyAskFrom = BuyLogic.step(index);
            box.setValue(BuyLogic.brief(s.buyAskFrom));
        }

        @Override
        public void playDownSound(SoundManager manager) {
            Sfx.click();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Settings s = Settings.get();
            // Le champ n'est plus en cours d'écriture : il montre le montant retenu.
            if (shown != s.buyAskFrom) text = BuyLogic.brief(shown = s.buyAskFrom);
            if (!box.isFocused() && !box.getValue().equals(text)) box.setValue(text);
            active = s.buyAsk;
            Market.field(g, box);
            int w = getWidth();
            if (w <= 0) return;
            int x = getX(), y = getY() + 7, knob = x + 1 + Math.round((w - 8) * BuyLogic.index(s.buyAskFrom) / (float) BuyLogic.LAST);
            Market.box(g, x, y, w, 3, Market.CARD, Market.LINE);
            g.fill(x + 1, y + 1, knob + 2, y + 2, s.buyAsk ? Market.GOLD : Market.DIM);
            Market.box(g, knob, y - 4, 6, 11, !s.buyAsk ? Market.HOVER : isHoveredOrFocused() ? Market.GOLD_HOVER : Market.GOLD, s.buyAsk ? Market.GOLD_DARK : Market.LINE);
        }
    }
}
