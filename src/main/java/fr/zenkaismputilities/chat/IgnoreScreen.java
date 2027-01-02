package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;

/** Players of the tab list on the left, ignored players with their note on the right. */
public final class IgnoreScreen extends ZScreen {
    private static final int TOP = 62, ROW = 16, CARD = 38;

    /** A row on the left; info is null for a name typed by hand. */
    private record Entry(String name, PlayerInfo info) {}

    private String search = "";
    private List<Entry> entries = new ArrayList<>();
    private EditBox newest;
    private int left, wide, half, rightX, rows, cards, scroll, cardScroll, ticks;

    public IgnoreScreen() {
        super(L.t("Ignored players"));
    }

    @Override
    protected void init() {
        wide = Math.min(420, width - 8);
        left = (width - wide) / 2;
        half = (wide - 24) / 2;
        rightX = left + 16 + half;
        rows = Math.max(1, (height - TOP - 32) / ROW);
        cards = Math.max(1, (height - TOP - 32) / CARD);

        EditBox box = Ui.input(left + 9, 45, half - 2, 14, L.t("Search"), 16);
        box.setValue(search);
        box.setHint(Ui.text(L.t("Search a player")));
        box.setResponder(v -> {
            search = v;
            scroll = 0;
            refresh();
        });
        addRenderableWidget(box);

        Settings s = Settings.get();
        addRenderableWidget(new Ui.Toggle(rightX, 43, half - 4, L.t("Hide their messages"),
                s.chat.ignoreOn, () -> {
            s.chat.ignoreOn = !s.chat.ignoreOn;
            rebuildWidgets();
        }).tip(L.t("OFF: their messages come back, but the list and the notes are kept.")));

        List<ChatSettings.Ignored> ignored = s.chat.ignored;
        cardScroll = Math.max(0, Math.min(cardScroll, ignored.size() - cards));
        newest = null;
        for (int i = 0; i < cards && i + cardScroll < ignored.size(); i++) {
            ChatSettings.Ignored player = ignored.get(i + cardScroll);
            int y = TOP + i * CARD;
            addRenderableWidget(new Ui.Btn(rightX + half - 66, y, 60, L.t("Unblock"), "", () -> {
                ignored.remove(player);
                refresh();
                rebuildWidgets();
            }).tip(L.t("Shows this player's messages again. The note is deleted.")));
            EditBox note = Ui.input(rightX + 3, y + 18, half - 10, 14, L.t("Note"), ChatSettings.MAX_NOTE);
            note.setValue(player.note);
            note.setHint(Ui.text(L.t("Reason (note)")));
            note.setResponder(v -> player.note = v);
            addRenderableWidget(note);
            if (i + cardScroll == 0) newest = note;
        }
        addRenderableWidget(new Ui.Btn(width / 2 - 60, height - 26, 120, L.t("Back"), "",
                () -> open(ConfigScreen.back())));
        refresh();
    }

    /** Left list: players already ignored are no longer in it. */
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
        // A player who is offline or in another lobby is not in the tab list.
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

    /** Left row under the mouse, or -1. */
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
        // The reason can be typed right away.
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

    private static PlayerSkin skin(ChatSettings.Ignored player) {
        var connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(player.name);
        if (info != null) return info.getSkin();
        // Offline: default head of the game.
        return DefaultPlayerSkin.get(UUID.nameUUIDFromBytes(player.name.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.frame(g, left, 2, wide, height - 4);
        Ui.banner(g, width / 2, 7, 180, L.t("Ignored players"));
        List<ChatSettings.Ignored> ignored = Settings.get().chat.ignored;
        Ui.draw(g, L.t("Click to ignore"), left + 9, 32, Ui.LABEL);
        Ui.draw(g, L.t("Ignored") + " (" + ignored.size() + ")", rightX + 2, 32, Ui.LABEL);

        int hover = hovered(mouseX, mouseY);
        for (int i = 0; i < rows && i + scroll < entries.size(); i++) {
            Entry entry = entries.get(i + scroll);
            int x = left + 8, y = TOP + i * ROW;
            g.fill(x, y, left + 2 + half, y + ROW - 1, i + scroll == hover ? Ui.ORANGE_DARK : Ui.ROW);
            if (entry.info() != null) PlayerFaceRenderer.draw(g, entry.info().getSkin(), x + 2, y + 1, 12);
            Ui.draw(g, entry.info() != null ? entry.name()
                    : L.t("Ignore %s").formatted(entry.name()), x + 18, y + 4, entry.info() != null ? Ui.TEXT : Ui.VALUE);
        }
        Ui.scrollbar(g, left + 4 + half, TOP, rows * ROW, scroll * ROW, (entries.size() - rows) * ROW);

        if (ignored.isEmpty()) Ui.draw(g, L.t("Nobody for now"), rightX + 2, TOP + 4, Ui.MUTED);
        for (int i = 0; i < cards && i + cardScroll < ignored.size(); i++) {
            ChatSettings.Ignored player = ignored.get(i + cardScroll);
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
