package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** À gauche les joueurs du tab, à droite les joueurs ignorés avec leur note. */
public final class IgnoreScreen extends ZScreen {
    private static final int TOP = 62, ROW = 16, CARD = 38;

    /** Une ligne de gauche ; info est null pour un pseudo tapé à la main. */
    private record Entry(String name, PlayerInfo info) {}

    private String search = "";
    private List<Entry> entries = new ArrayList<>();
    private EditBox newest;
    private int left, wide, half, rightX, rows, cards, scroll, cardScroll, ticks;

    public IgnoreScreen() {
        super(L.t("Ignored players", "Joueurs ignorés"));
    }

    @Override
    protected void init() {
        wide = Math.min(420, width - 8);
        left = (width - wide) / 2;
        half = (wide - 24) / 2;
        rightX = left + 16 + half;
        rows = Math.max(1, (height - TOP - 32) / ROW);
        cards = Math.max(1, (height - TOP - 32) / CARD);

        EditBox box = Ui.input(left + 9, 45, half - 2, 14, L.t("Search", "Recherche"), 16);
        box.setValue(search);
        box.setHint(Ui.text(L.t("Search a player", "Rechercher un pseudo")));
        box.setResponder(v -> {
            search = v;
            scroll = 0;
            refresh();
        });
        addRenderableWidget(box);

        Settings s = Settings.get();
        addRenderableWidget(new Ui.Toggle(rightX, 43, half - 4, L.t("Hide their messages", "Cacher leurs messages"),
                s.ignoreOn, () -> {
            s.ignoreOn = !s.ignoreOn;
            rebuildWidgets();
        }).tip(L.t("OFF: their messages come back, but the list and the notes are kept.",
                "NON : leurs messages reviennent, mais la liste et les notes sont gardées.")));

        List<Settings.Ignored> ignored = s.ignored;
        cardScroll = Math.max(0, Math.min(cardScroll, ignored.size() - cards));
        newest = null;
        for (int i = 0; i < cards && i + cardScroll < ignored.size(); i++) {
            Settings.Ignored player = ignored.get(i + cardScroll);
            int y = TOP + i * CARD;
            addRenderableWidget(new Ui.Btn(rightX + half - 66, y, 60, L.t("Unblock", "Débloquer"), "", () -> {
                ignored.remove(player);
                refresh();
                rebuildWidgets();
            }).tip(L.t("Shows this player's messages again. The note is deleted.",
                    "Réaffiche les messages de ce joueur. La note est supprimée.")));
            EditBox note = Ui.input(rightX + 3, y + 18, half - 10, 14, L.t("Note", "Note"), Settings.MAX_NOTE);
            note.setValue(player.note);
            note.setHint(Ui.text(L.t("Reason (note)", "Raison (note)")));
            note.setResponder(v -> player.note = v);
            addRenderableWidget(note);
            if (i + cardScroll == 0) newest = note;
        }
        addRenderableWidget(new Ui.Btn(width / 2 - 60, height - 26, 120, L.t("Back", "Retour"), "",
                () -> open(new ConfigScreen())));
        refresh();
    }

    /** Liste de gauche : les joueurs déjà ignorés n'y sont plus. */
    private void refresh() {
        String typed = search.trim(), wanted = typed.toLowerCase(Locale.ROOT);
        List<Entry> found = new ArrayList<>();
        boolean exact = false;
        for (PlayerInfo info : ChatFilter.online()) {
            String name = info.getProfile().getName();
            if (name.equalsIgnoreCase(typed)) exact = true;
            if (name.toLowerCase(Locale.ROOT).contains(wanted) && ChatFilter.find(name) == null) {
                found.add(new Entry(name, info));
            }
        }
        // Un joueur déconnecté ou sur un autre lobby n'est pas dans le tab.
        if (!exact && ChatLogic.validName(typed) && !ChatFilter.isSelf(typed) && ChatFilter.find(typed) == null) {
            found.add(new Entry(typed, null));
        }
        entries = found;
        scroll = Math.max(0, Math.min(scroll, entries.size() - rows));
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0) refresh();
    }

    /** Ligne de gauche sous la souris, ou -1. */
    private int hovered(double mouseX, double mouseY) {
        if (mouseX < left + 8 || mouseX >= left + 2 + half || mouseY < TOP) return -1;
        int row = (int) (mouseY - TOP) / ROW;
        return row < rows && row + scroll < entries.size() ? row + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int index = hovered(mouseX, mouseY);
        if (button != 0 || index < 0 || !ChatFilter.ignore(entries.get(index).name())) return false;
        cardScroll = 0;
        rebuildWidgets();
        // La raison peut être tapée tout de suite.
        if (newest != null) setFocused(newest);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = (int) Math.signum(scrollY);
        if (mouseX < rightX) {
            scroll = Math.max(0, Math.min(scroll - step, entries.size() - rows));
        } else {
            cardScroll -= step;
            rebuildWidgets();
        }
        return true;
    }

    private static PlayerSkin skin(Settings.Ignored player) {
        var connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(player.name);
        if (info != null) return info.getSkin();
        // Déconnecté : tête par défaut du jeu.
        return DefaultPlayerSkin.get(UUID.nameUUIDFromBytes(player.name.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.frame(g, left, 2, wide, height - 4);
        Ui.banner(g, width / 2, 7, 180, L.t("Ignored players", "Joueurs ignorés"));
        List<Settings.Ignored> ignored = Settings.get().ignored;
        Ui.draw(g, L.t("Click to ignore", "Clique pour ignorer"), left + 9, 32, Ui.LABEL);
        Ui.draw(g, L.t("Ignored", "Ignorés") + " (" + ignored.size() + ")", rightX + 2, 32, Ui.LABEL);

        int hover = hovered(mouseX, mouseY);
        for (int i = 0; i < rows && i + scroll < entries.size(); i++) {
            Entry entry = entries.get(i + scroll);
            int x = left + 8, y = TOP + i * ROW;
            g.fill(x, y, left + 2 + half, y + ROW - 1, i + scroll == hover ? Ui.ORANGE_DARK : Ui.ROW);
            if (entry.info() != null) PlayerFaceRenderer.draw(g, entry.info().getSkin(), x + 2, y + 1, 12);
            Ui.draw(g, entry.info() != null ? entry.name()
                    : L.t("Ignore %s", "Ignorer %s").formatted(entry.name()), x + 18, y + 4, entry.info() != null ? Ui.TEXT : Ui.VALUE);
        }
        Ui.scrollbar(g, left + 4 + half, TOP, rows * ROW, scroll * ROW, (entries.size() - rows) * ROW);

        if (ignored.isEmpty()) Ui.draw(g, L.t("Nobody for now", "Personne pour l'instant"), rightX + 2, TOP + 4, Ui.MUTED);
        for (int i = 0; i < cards && i + cardScroll < ignored.size(); i++) {
            Settings.Ignored player = ignored.get(i + cardScroll);
            int y = TOP + i * CARD;
            g.fill(rightX, y - 1, rightX + half - 4, y + CARD - 3, Ui.ROW);
            PlayerFaceRenderer.draw(g, skin(player), rightX + 3, y + 2, 12);
            g.enableScissor(rightX + 18, y, rightX + half - 68, y + 16);
            Ui.draw(g, player.name, rightX + 19, y + 4, Ui.TEXT);
            g.disableScissor();
        }
        Ui.scrollbar(g, rightX + half - 2, TOP, cards * CARD, cardScroll * CARD, (ignored.size() - cards) * CARD);
    }
}
