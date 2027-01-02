package fr.zenkaismputilities.market;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.util.List;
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

/**
 * "Are you sure?" before an expensive market purchase (/ah), an idea from a player. The purchase request is stopped (compat
 * MarketBuyMixin) and only goes on with a click on Yes. The window is drawn over the market without closing it: once closed, the server
 * would no longer send its listings. The amount is set in the market header.
 */
public final class BuyConfirm {
    private BuyConfirm() {}

    private static final String PACK = "com.nonopichy.yggdrasilremake.client.";
    private static final int W = 230, H = 122;
    /** A double click on Buy must not confirm anything. */
    private static final long SHIELD_MS = 400;

    /** The market the question is asked on; null: no question. */
    private static Screen asked;
    private static String id;
    private static long price, since;
    private static ItemStack item = ItemStack.EMPTY;
    private static Object seen;
    private static Market.Button yes, no;
    private static boolean passing;
    private static EditBox field;

    // ------------------------------------------------------------------ the purchase

    /** Every market purchase goes through here: true to stop it. */
    public static boolean holds(String listing) {
        Settings s = Settings.get();
        Screen screen = Minecraft.getInstance().screen;
        if (passing || !s.market.buyAsk || screen == null || !screen.getClass().getName().equals(MarketButton.MARKET)) return false;
        id = listing;
        item = ItemStack.EMPTY;
        price = -1;
        read();
        if (!BuyLogic.asks(true, price, s.market.buyAskFrom)) return false;
        asked = screen;
        since = System.currentTimeMillis();
        yes = new Market.Button(0, 0, (W - 28) / 2, 20, () -> L.t("Yes, buy"), BuyConfirm::buy).look(Market.Look.RED);
        no = new Market.Button(0, 0, (W - 28) / 2, 20, () -> L.t("No"), BuyConfirm::close).look(Market.Look.GOLD);
        return true;
    }

    /** Price and item of the listing. False: it is no longer on sale. Unreadable: price at -1, and the question is asked anyway. */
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

    /** The list may have changed during the question: listing gone, or another price. */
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

    // ------------------------------------------------------------------ the question

    private static boolean on(ScreenEvent event) {
        return asked != null && event.getScreen() == asked;
    }

    /** The market stays drawn below, but without the mouse: neither hover nor tooltip over the question. */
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
        // In front of the market items, drawn up to 350.
        g.pose().translate(0, 0, 500);
        g.fill(0, 0, screen.width, screen.height, 0xA0000000);
        g.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xFFB8402E);
        Market.box(g, x, y, W, H, Market.PANEL, Market.GOLD);
        g.pose().pushPose();
        g.pose().translate(x + W / 2f, y + 16, 0);
        g.pose().scale(1.5f, 1.5f, 1f);
        Market.center(g, L.t("Are you sure?"), 0, -4, (int) ((W - 20) / 1.5f), Market.GOLD_LIGHT);
        g.pose().popPose();
        if (!item.isEmpty()) {
            g.renderItem(item, x + 12, y + 34);
            g.renderItemDecorations(Ui.font(), item, x + 12, y + 34);
            name(g, x + 36, y + 33, W - 48);
        }
        Market.draw(g, price < 1 ? L.t("Price: unreadable") : L.t("Price: %s $").formatted(SellLogic.format(price)),
                x + (item.isEmpty() ? 12 : 36), y + 45, price < 1 ? Market.RED : Market.GOLD);
        no.setPosition(x + 10, y + 66);
        yes.setPosition(x + 18 + no.getWidth(), y + 66);
        no.render(g, event.getMouseX(), event.getMouseY(), event.getPartialTick());
        yes.render(g, event.getMouseX(), event.getMouseY(), event.getPartialTick());
        g.fill(x + 10, y + 95, x + W - 10, y + 96, Market.LINE);
        Market.center(g, L.t("Asked from %s $. Change it at the top of the market.").formatted(BuyLogic.brief(Settings.get().market.buyAskFrom)),
                x + W / 2, y + 104, W - 16, Market.DIM);
        g.flush();
        g.pose().popPose();
    }

    /** Item name, shrunk when it sticks out. */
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
        if (!no.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton()))
            yes.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton());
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

    /** Escape: no. Enter and Space confirm nothing, a purchase requires a real click. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (on(event)) {
            event.setCanceled(true);
            if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) close();
        } else if (field != null && field.isFocused() && event.getScreen().getFocused() == field
                && (event.getKeyCode() == GLFW.GLFW_KEY_ENTER || event.getKeyCode() == GLFW.GLFW_KEY_KP_ENTER)) {
            // Enter: amount finished, the field shows what was understood.
            event.setCanceled(true);
            event.getScreen().setFocused(null);
        }
    }

    // ------------------------------------------------------------------ the amount, in the market header

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!screen.getClass().getName().equals(MarketButton.MARKET)) return;
        Settings s = Settings.get();
        int w = MarketButton.width(screen), left = MarketButton.left(screen) + 10 + Ui.width(title()) + 10,
                y = MarketButton.top(screen) + 5;
        // On the right: the cross, the bell, then the player's money.
        int free = MarketButton.left(screen) + w - 56 - Ui.width("999.99M $") - 10 - left;
        String label = L.t("Confirm from");
        int fieldW = Math.min(56, free - 20), sure = Ui.width(label) + 22, room = free - fieldW - 4;
        if (fieldW < 36) return;
        int track = room - sure - 4 >= 44 ? Math.min(110, room - sure - 4) : room - 16 - 4 >= 44 ? Math.min(110, room - 20) : 0;
        boolean named = track > 0 ? room - track - 4 >= sure : room >= sure;
        int check = named ? sure : 16, total = check + 4 + (track > 0 ? track + 4 : 0) + fieldW, x = left + (free - total) / 2;
        String tip = L.t("Asks if you are sure before you buy a listing at this price or more. Write 100M, 1.5B or the full number. Added by %s.")
                .formatted(ZenkaiSMPUtilities.NAME);
        event.addListener(new Market.Button(x, y, check, 16, () -> named ? label : "", () -> s.market.buyAsk = !s.market.buyAsk).check()
                .lit(() -> s.market.buyAsk).tip(tip));
        field = Market.input(x + total - fieldW, y, fieldW, L.t("Amount"), "100M", 24);
        field.setValue(BuyLogic.brief(s.market.buyAskFrom));
        field.setTooltip(Tooltip.create(Ui.text(tip)));
        field.setResponder(text -> {
            long value = SellLogic.parsePrice(text);
            field.setTextColor(value < 1 ? Market.RED : Market.TEXT);
            if (value > 0) s.market.buyAskFrom = value;
        });
        event.addListener(new Track(x + check + 4, y, track, field, tip));
        event.addListener(field);
    }

    /** Market title, in the language chosen in ZenkaiExtra. */
    private static String title() {
        try {
            return (String) Reflect.method(Class.forName(PACK + "zenkai.lang.ClientLang"), "t", String.class).invoke(null, "Player market");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return "Player market";
        }
    }

    /** Stepped slider, and the background of the field. Without a width: only the background. */
    private static final class Track extends AbstractWidget {
        private final EditBox box;
        private long shown;
        private String text = "";

        Track(int x, int y, int w, EditBox box, String tip) {
            super(x, y, w, 16, Ui.text(L.t("Amount")));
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
            s.market.buyAskFrom = BuyLogic.step(index);
            box.setValue(BuyLogic.brief(s.market.buyAskFrom));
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
            // The field is no longer being written: it shows the amount kept.
            if (shown != s.market.buyAskFrom) text = BuyLogic.brief(shown = s.market.buyAskFrom);
            if (!box.isFocused() && !box.getValue().equals(text)) box.setValue(text);
            active = s.market.buyAsk;
            Market.field(g, box);
            int w = getWidth();
            if (w <= 0) return;
            int x = getX(), y = getY() + 7, knob = x + 1 + Math.round((w - 8) * BuyLogic.index(s.market.buyAskFrom) / (float) BuyLogic.LAST);
            Market.box(g, x, y, w, 3, Market.CARD, Market.LINE);
            g.fill(x + 1, y + 1, knob + 2, y + 2, s.market.buyAsk ? Market.GOLD : Market.DIM);
            Market.box(g, knob, y - 4, 6, 11, !s.market.buyAsk ? Market.HOVER : isHoveredOrFocused() ? Market.GOLD_HOVER : Market.GOLD,
                    s.market.buyAsk ? Market.GOLD_DARK : Market.LINE);
        }
    }
}
