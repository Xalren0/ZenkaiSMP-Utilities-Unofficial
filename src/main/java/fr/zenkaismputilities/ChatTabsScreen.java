package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;

/** Onglets du chat : à gauche la liste, à droite le nom et les types de messages de l'onglet choisi. */
public final class ChatTabsScreen extends ZScreen {
    private static final int TOP = 48, ROW = 18, H = 232;

    private final Screen parent;
    /** Onglet choisi, 0 pour Tout. */
    private int chosen;
    private boolean deleting;
    private int left, wide, y0, rightX, rightW;

    public ChatTabsScreen(Screen parent) {
        this(parent, 1);
    }

    ChatTabsScreen(Screen parent, int chosen) {
        super(L.t("Chat tabs", "Onglets du chat"));
        this.parent = parent;
        this.chosen = chosen;
    }

    private static String name(TabLogic.Kind kind) {
        return switch (kind) {
            case GLOBAL -> L.t("Global chat", "Chat global");
            case CLAN -> L.t("Clan chat", "Chat du clan");
            case CLAN_NEWS -> L.t("Clan news", "Infos du clan");
            case DM -> L.t("Private messages", "Messages privés");
            case PARTY -> L.t("DMZ party", "Groupe DMZ");
            case MENTION -> L.t("My name in the chat", "Mon pseudo dans le chat");
            case DUNGEON -> L.t("Dungeons and bosses", "Donjons et boss");
            case TRADE -> L.t("My sales and payments", "Mes ventes et paiements");
            case ADS -> L.t("Server announcements", "Annonces du serveur");
            case OTHER -> L.t("Everything else", "Tout le reste");
        };
    }

    /** Valeur du bouton qui ouvre cet écran. */
    static String count() {
        return Settings.get().tabs.size() + 1 + " / " + (Settings.MAX_TABS + 1);
    }

    @Override
    protected void init() {
        List<Settings.ChatTab> tabs = Settings.get().tabs;
        chosen = Math.max(0, Math.min(chosen, tabs.size()));
        wide = Math.min(420, width - 8);
        left = (width - wide) / 2;
        y0 = Math.max(0, (height - H) / 2);
        rightX = left + 124;
        rightW = wide - 134;
        for (int i = 0; i <= tabs.size(); i++) {
            int index = i;
            addRenderableWidget(new Ui.Btn(left + 9, y0 + TOP + i * ROW, 106, i == 0 ? L.t("All", "Tout") : ChatTabs.name(tabs.get(i - 1)), "",
                    () -> show(index)).lit(i == chosen));
        }
        if (tabs.size() < Settings.MAX_TABS) {
            addRenderableWidget(new Ui.Btn(left + 9, y0 + TOP + (tabs.size() + 1) * ROW + 4, 106, L.t("+ Add a tab", "+ Ajouter un onglet"), "", () -> {
                tabs.add(new Settings.ChatTab(L.t("Tab %s", "Onglet %s").formatted(tabs.size() + 2)));
                show(tabs.size());
            }));
        }
        if (chosen > 0) tab(tabs.get(chosen - 1));
        addRenderableWidget(new Ui.Btn(width / 2 - 60, y0 + H - 26, 120, L.t("Back", "Retour"), "", this::onClose));
    }

    private void show(int index) {
        chosen = index;
        deleting = false;
        rebuildWidgets();
    }

    private void tab(Settings.ChatTab tab) {
        EditBox name = Ui.input(rightX + 40, y0 + TOP + 1, rightW - 118, 14, L.t("Name", "Nom"), Settings.MAX_TAB_NAME);
        name.setValue(ChatTabs.name(tab));
        name.setResponder(v -> tab.name = v);
        addRenderableWidget(name);
        addRenderableWidget(new Ui.Btn(rightX + rightW - 72, y0 + TOP, 72, deleting ? L.t("Sure?", "Sûr ?") : L.t("Delete", "Supprimer"), "", () -> {
            if (deleting) Settings.get().tabs.remove(tab);
            deleting = !deleting;
            rebuildWidgets();
        }).tip(L.t("Its messages stay in All.", "Ses messages restent dans Tout.")));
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
        // Les choix viennent peut-être de changer : la liste affichée est refaite.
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
        Ui.banner(g, width / 2, y0 + 7, 220, L.t("Chat tabs", "Onglets du chat"));
        Ui.center(g, L.t("Above the chat, when it is open. No message is ever lost: All keeps everything.",
                "Au-dessus du chat, quand il est ouvert. Aucun message n'est perdu : Tout garde tout."), width / 2, y0 + 31, wide - 20, Ui.LABEL);
        if (chosen == 0) {
            Ui.center(g, L.t("This tab shows every message.", "Cet onglet montre tous les messages."), rightX + rightW / 2, y0 + TOP + 60, rightW, Ui.LABEL);
            return;
        }
        Ui.draw(g, L.t("Name", "Nom"), rightX + 3, y0 + TOP + 4, Ui.LABEL);
        Ui.section(g, L.t("Messages shown", "Messages affichés"), rightX, y0 + TOP + 22, rightW);
    }
}
