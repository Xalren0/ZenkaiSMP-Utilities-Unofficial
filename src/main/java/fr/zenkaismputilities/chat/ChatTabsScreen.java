package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Chat tabs: the list on the left, the name and message kinds of the chosen tab on the right. */
public final class ChatTabsScreen extends ZScreen {
    private static final int TOP = 48, ROW = 18, H = 232;

    private final Screen parent;
    /** Chosen tab, 0 for All. */
    private int chosen;
    private boolean deleting;
    private int left, wide, y0, rightX, rightW;

    public ChatTabsScreen(Screen parent) {
        this(parent, 1);
    }

    ChatTabsScreen(Screen parent, int chosen) {
        super(L.t("Chat tabs"));
        this.parent = parent;
        this.chosen = chosen;
    }

    private static String name(TabLogic.Kind kind) {
        return switch (kind) {
            case GLOBAL -> L.t("Global chat");
            case CLAN -> L.t("Clan chat");
            case CLAN_NEWS -> L.t("Clan news");
            case DM -> L.t("Private messages");
            case PARTY -> L.t("DMZ party");
            case MENTION -> L.t("My name in the chat");
            case DUNGEON -> L.t("Dungeons and bosses");
            case TRADE -> L.t("My sales and payments");
            case ADS -> L.t("Server announcements");
            case OTHER -> L.t("Everything else");
        };
    }

    /** Value of the button that opens this screen. */
    public static String count() {
        return Settings.get().chat.tabs.size() + 1 + " / " + (ChatSettings.MAX_TABS + 1);
    }

    @Override
    protected void init() {
        List<ChatSettings.ChatTab> tabs = Settings.get().chat.tabs;
        chosen = Math.max(0, Math.min(chosen, tabs.size()));
        wide = Math.min(420, width - 8);
        left = (width - wide) / 2;
        y0 = Math.max(0, (height - H) / 2);
        rightX = left + 124;
        rightW = wide - 134;
        for (int i = 0; i <= tabs.size(); i++) {
            int index = i;
            addRenderableWidget(new Ui.Btn(left + 9, y0 + TOP + i * ROW, 106, i == 0 ? L.t("All") : ChatTabs.name(tabs.get(i - 1)), "",
                    () -> show(index)).lit(i == chosen));
        }
        if (tabs.size() < ChatSettings.MAX_TABS) {
            addRenderableWidget(new Ui.Btn(left + 9, y0 + TOP + (tabs.size() + 1) * ROW + 4, 106, L.t("+ Add a tab"), "", () -> {
                tabs.add(new ChatSettings.ChatTab(L.t("Tab %s").formatted(tabs.size() + 2)));
                show(tabs.size());
            }));
        }
        if (chosen > 0) tab(tabs.get(chosen - 1));
        addRenderableWidget(new Ui.Btn(width / 2 - 60, y0 + H - 26, 120, L.t("Back"), "", this::onClose));
    }

    private void show(int index) {
        chosen = index;
        deleting = false;
        rebuildWidgets();
    }

    private void tab(ChatSettings.ChatTab tab) {
        EditBox name = Ui.input(rightX + 40, y0 + TOP + 1, rightW - 118, 14, L.t("Name"), ChatSettings.MAX_TAB_NAME);
        name.setValue(ChatTabs.name(tab));
        name.setResponder(v -> tab.name = v);
        addRenderableWidget(name);
        addRenderableWidget(new Ui.Btn(rightX + rightW - 72, y0 + TOP, 72, deleting ? L.t("Sure?") : L.t("Delete"), "", () -> {
            if (deleting) Settings.get().chat.tabs.remove(tab);
            deleting = !deleting;
            rebuildWidgets();
        }).tip(L.t("Its messages stay in All.")));
        TabLogic.Kind[] kinds = TabLogic.Kind.values();
        int half = (rightW - 4) / 2;
        for (int i = 0; i < kinds.length; i++) {
            String id = kinds[i].name();
            boolean on = tab.kinds.contains(id);
            addRenderableWidget(new Ui.Toggle(rightX + i % 2 * (half + 4), y0 + TOP + 42 + i / 2 * ROW, half, name(kinds[i]), on, () -> {
                if (on) tab.kinds.remove(id);
                else tab.kinds.add(id);
                rebuildWidgets();
            }).tip(kinds[i].sample.replace("%s", minecraft.getUser().getName())));
        }
    }

    @Override
    public void removed() {
        super.removed();
        // The choices may have just changed: the displayed list is rebuilt.
        ChatTabs.select(ChatTabs.active());
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, y0 + 2, wide, H - 4);
        Ui.banner(g, width / 2, y0 + 7, 220, L.t("Chat tabs"));
        Ui.center(g, L.t("Above the chat, when it is open. No message is ever lost: All keeps everything."), width / 2, y0 + 31, wide - 20, Ui.LABEL);
        if (chosen == 0) {
            Ui.center(g, L.t("This tab shows every message."), rightX + rightW / 2, y0 + TOP + 60, rightW, Ui.LABEL);
            return;
        }
        Ui.draw(g, L.t("Name"), rightX + 3, y0 + TOP + 4, Ui.LABEL);
        Ui.section(g, L.t("Messages shown"), rightX, y0 + TOP + 22, rightW);
    }
}
