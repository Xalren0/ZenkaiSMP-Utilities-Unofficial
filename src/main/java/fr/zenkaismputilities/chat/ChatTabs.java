package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.HudAlpha;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.hud.HudLayout;
import fr.zenkaismputilities.mixin.ChatScreenAccess;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Chat tabs and emote bar, visible while the chat is open. A tab only filters what is shown: the game keeps every message, and the list
 * is rebuilt when the tab changes.
 */
public final class ChatTabs {
    private ChatTabs() {}

    private static final int H = 13, CELL = 14, PLUS = 13;
    /** 0: everything. Then those of the settings. */
    private static int active;
    private static final boolean[] UNREAD = new boolean[ChatSettings.MAX_TABS + 1];
    /** Follows multi-line announcements; starts over when the list is rebuilt. */
    private static AdLogic.Reader reader = new AdLogic.Reader();
    /** Place of the tabs, and of the + last, recomputed on every frame of the open chat. */
    private static final int[] LEFT = new int[ChatSettings.MAX_TABS + 2], WIDE = new int[ChatSettings.MAX_TABS + 2];
    private static int top, count;
    /** The bar: the player's emotes, then all the others of the server, reached with the wheel. */
    private static List<Emotes.Emote> bar = List.of();
    private static int shift;

    private static boolean on() {
        Settings s = Settings.get();
        return s.chat.chatTabs && !s.chat.tabs.isEmpty();
    }

    static String name(ChatSettings.ChatTab tab) {
        return tab.name == null || tab.name.isBlank() ? L.t("Clan and DMs") : tab.name;
    }

    static int active() {
        return active;
    }

    /** Rebuilds the displayed list, for example after a settings change. */
    public static void select(int index) {
        active = on() && index <= Settings.get().chat.tabs.size() ? Math.max(0, index) : 0;
        UNREAD[active] = false;
        ChatSelect.clear();
        Minecraft.getInstance().gui.getChat().rescaleChat();
    }

    /** The list is about to be rebuilt, from the oldest message to the newest. */
    public static void replay() {
        reader = new AdLogic.Reader();
        ChatSelect.clear();
    }

    /** Game history: without tabs, only the most recent messages; with them, rare messages stay longer. */
    public static void trim(List<GuiMessage> messages) {
        String name = Minecraft.getInstance().getUser().getName();
        TabLogic.trim(messages, Settings.get().chat.chatHistory, message -> on() && TabLogic.rare(message.content().getString(), name));
    }

    /** True when this message belongs to the displayed tab. again: the list is being rebuilt, this is not a new message. */
    public static boolean shows(Component message, int time, boolean again) {
        if (!on()) return true;
        if (again && active == 0 || ChatSave.isMark(message)) return true;
        Settings s = Settings.get();
        if (active > s.chat.tabs.size()) active = 0;
        String line = message.getString();
        boolean advert = reader.read(line, time * 50L, id -> true) != AdLogic.Verdict.SHOW;
        String kind = TabLogic.of(line, advert).name();
        boolean mine = active == 0;
        for (int i = 1; i <= s.chat.tabs.size(); i++) {
            if (again && i != active || !again && i != active && UNREAD[i]) continue;
            List<String> kinds = s.chat.tabs.get(i - 1).kinds;
            if (!kinds.contains(kind) && !(kinds.contains(TabLogic.Kind.MENTION.name())
                    && TabLogic.mentions(line, Minecraft.getInstance().getUser().getName()))) continue;
            if (i == active) mine = true;
            else UNREAD[i] = true;
        }
        return mine;
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        if (!ChatKeep.on()) Arrays.fill(UNREAD, false);
    }

    // ------------------------------------------------------------------ open chat

    /** The chat is open and visible. */
    static boolean open(Screen screen) {
        return screen instanceof ChatScreen && !Minecraft.getInstance().options.hideGui && !Settings.get().hud.isHidden(HudLayout.CHAT);
    }

    /** A list of commands or names is shown: it goes before us. */
    private static boolean busy(Screen screen) {
        return ((ChatScreenAccess) screen).zenkaismp$suggestions().isVisible();
    }

    private static EditBox input(Screen screen) {
        return ((ChatScreenAccess) screen).zenkaismp$input();
    }

    private static boolean emotes(Screen screen) {
        // In bed, a game button takes this place.
        return Settings.get().chat.emoteBar && Emotes.ready() && screen.getClass() == ChatScreen.class
                && !input(screen).getValue().startsWith("/") && !busy(screen);
    }

    @SubscribeEvent
    public static void onOpen(ScreenEvent.Init.Post event) {
        // Only once per opening: emotes do not move under the mouse.
        if (event.getScreen() instanceof ChatScreen) {
            shift = 0;
            bar = Settings.get().chat.emoteBar ? Emotes.barThenAll() : List.of();
        }
    }

    @SubscribeEvent
    public static void onClose(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof ChatScreen) ChatSelect.clear();
    }

    /** Above the chat, wherever it is; below when it touches the top of the screen. */
    private static void place(Screen screen) {
        Settings s = Settings.get();
        ChatComponent chat = Minecraft.getInstance().gui.getChat();
        int w = screen.width, h = screen.height;
        double[] box = HudLayout.box(HudLayout.CHAT, w, h), shown = HudLayout.shown(HudLayout.CHAT, w, h);
        double k = shown[2] / box[2], tall = ChatSelect.height(chat);
        int up = (int) (shown[1] + (h - 40 - tall - box[1]) * k), down = (int) (shown[1] + (h - 40 - box[1]) * k);
        top = up - H - 1;
        if (top < 1) top = down + H + 2 < h - 44 ? down + 2 : 1;
        count = s.chat.tabs.size() + 1;
        int most = Math.min(80, (w - PLUS - 8) / count - 2), total = 0;
        for (int i = 0; i < count; i++) {
            WIDE[i] = Math.min(most, Math.max(30, Ui.width(label(i)) + 12));
            total += WIDE[i] + 2;
        }
        WIDE[count] = count <= ChatSettings.MAX_TABS ? PLUS : 0;
        int x = (int) Math.max(2, Math.min(shown[0] + 2, w - total - PLUS - 2));
        for (int i = 0; i <= count; i++) {
            LEFT[i] = x;
            x += WIDE[i] + 2;
        }
    }

    private static String label(int index) {
        return index == 0 ? L.t("All") : name(Settings.get().chat.tabs.get(index - 1));
    }

    /** Tab under the mouse, count for the +, or -1. */
    private static int tabAt(double mouseX, double mouseY) {
        if (mouseY < top || mouseY >= top + H) return -1;
        for (int i = 0; i <= count; i++) if (mouseX >= LEFT[i] && mouseX < LEFT[i] + WIDE[i]) return i;
        return -1;
    }

    /** Displayed emotes: the + slot always keeps its place, even on a small screen. */
    private static int fits(Screen screen) {
        return Math.min(Math.min(bar.size(), Math.max(1, Emotes.chosen())), (screen.width - 6) / CELL - 1);
    }

    /** Emote under the mouse, fits() for the +, or -1. */
    private static int emoteAt(Screen screen, double mouseX, double mouseY) {
        int y = screen.height - 15 - CELL, index = (int) Math.floor((mouseX - 3) / CELL);
        return mouseY >= y && mouseY < y + CELL && index >= 0 && index <= fits(screen) ? index : -1;
    }

    /** Before ZenkaiExtra: its emote window is drawn on top. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!open(screen)) return;
        GuiGraphics g = event.getGuiGraphics();
        int mx = event.getMouseX(), my = event.getMouseY();
        boolean before = HudEraser.beginOwn();
        String tip = null;
        if (on()) {
            place(screen);
            int hover = busy(screen) ? -1 : tabAt(mx, my);
            for (int i = 0; i <= count; i++) if (WIDE[i] > 0) tab(g, i, i == hover);
            if (hover == count) tip = L.t("Add a tab");
            else if (hover > 0) tip = L.t("Right click: name and messages");
        }
        if (emotes(screen)) {
            int y = screen.height - 15 - CELL, hover = emoteAt(screen, mx, my), size = fits(screen);
            HudAlpha.begin(g, hover >= 0 ? 1 : Settings.get().chat.emoteOpacity);
            g.fill(2, y - 1, 4 + (size + 1) * CELL, y + CELL + 1, Ui.LINE);
            g.fill(3, y, 3 + (size + 1) * CELL, y + CELL, 0xE0000000 | Ui.INNER & 0xFFFFFF);
            if (hover >= 0) g.fill(3 + hover * CELL, y, 3 + (hover + 1) * CELL, y + CELL, Ui.ORANGE_DARK);
            for (int i = 0; i < size; i++) Ui.emote(g, bar.get(shift + i).glyph(), 5 + i * CELL, y + 3);
            Ui.center(g, "+", 3 + size * CELL + CELL / 2, y + 3, CELL, hover == size ? Ui.TEXT : Ui.LABEL);
            HudAlpha.end(g);
            if (hover == size) tip = L.t("Edit the emote bar. Mouse wheel here: every emote");
            else if (hover >= 0) tip = ":" + bar.get(shift + hover).name() + ":";
        }
        ChatSelect.frame(g, screen, mx, my);
        if (tip != null) g.renderTooltip(Ui.font(), Ui.text(tip), mx, my);
        HudEraser.endOwn(before);
    }

    private static void tab(GuiGraphics g, int index, boolean hover) {
        int x = LEFT[index], w = WIDE[index];
        boolean lit = index == active && index < count;
        g.fill(x, top, x + w, top + H, lit ? Ui.ORANGE : Ui.LINE);
        g.fill(x + 1, top + 1, x + w - 1, top + H - (lit ? 2 : 1), hover || lit ? Ui.HOVER : 0xD0000000 | Ui.INNER & 0xFFFFFF);
        Ui.center(g, index == count ? "+" : label(index), x + w / 2, top + 3, w - 8, lit ? Ui.VALUE : hover ? Ui.TEXT : Ui.LABEL);
        // Dot: messages are waiting in this tab.
        if (index < count && UNREAD[index]) g.fill(x + w - 4, top + 1, x + w - 1, top + 4, Ui.SECTION);
    }

    /** Last: the ZenkaiExtra emote window keeps its clicks. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!open(screen) || busy(screen)) return;
        double x = event.getMouseX(), y = event.getMouseY();
        int button = event.getButton();
        if (ChatSelect.copyClicked(x, y, button)) {
            event.setCanceled(true);
            return;
        }
        int tab = on() ? tabAt(x, y) : -1;
        if (tab >= 0) {
            event.setCanceled(true);
            if (tab == count || button == 1 && tab > 0) {
                Settings s = Settings.get();
                if (tab == count) s.chat.tabs.add(new ChatSettings.ChatTab(L.t("Tab %s").formatted(count + 1)));
                Sfx.click();
                // The text already typed comes back with the chat.
                Minecraft.getInstance().setScreen(new ChatTabsScreen(new ChatScreen(input(screen).getValue()), tab));
            } else if (button == 0) {
                Sfx.click();
                select(tab);
            }
            return;
        }
        int emote = button <= 1 && emotes(screen) ? emoteAt(screen, x, y) : -1;
        if (emote >= 0) {
            if (button == 1 || emote == fits(screen)) {
                Sfx.click();
                Minecraft.getInstance().setScreen(new EmoteScreen(new ChatScreen(input(screen).getValue())));
            } else input(screen).insertText(bar.get(shift + emote).glyph());
            event.setCanceled(true);
            return;
        }
        if (button == 0 && ChatSelect.press(x, y)) event.setCanceled(true);
    }

    /** Wheel over the bar: the next emotes, up to the last one of the server. After ZenkaiExtra, which keeps the wheel of its window. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        Screen screen = event.getScreen();
        if (!open(screen) || !emotes(screen) || emoteAt(screen, event.getMouseX(), event.getMouseY()) < 0) return;
        shift = Math.max(0, Math.min(bar.size() - fits(screen), shift - (int) Math.signum(event.getDeltaY()) * 4));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getButton() == 0 && event.getScreen() instanceof ChatScreen
                && ChatSelect.release(event.getScreen(), event.getMouseX(), event.getMouseY())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (event.getScreen() instanceof ChatScreen && Screen.isCopy(event.getKeyCode()) && ChatSelect.copy()) event.setCanceled(true);
    }
}
