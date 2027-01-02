package fr.zenkaismputilities.chat;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Chat sound alert: the player's name, their words, and the sound played. */
public final class MentionScreen extends ZScreen {
    private static final int ROW = 16, COLUMNS = 2;

    private final Screen back;
    private String typed = "";
    private EditBox box;
    private int left, wide, top, rows, scroll;

    public MentionScreen(Screen back) {
        super(L.t("Chat sound alert"));
        this.back = back;
    }

    public static String state() {
        Settings s = Settings.get();
        return "" + ((s.chat.mentionName ? 1 : 0) + s.chat.mentionWords.size());
    }

    @Override
    public void onClose() {
        open(back);
    }

    @Override
    public void removed() {
        Sfx.quiet();
        super.removed();
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        wide = Math.min(340, width - 8);
        left = (width - wide) / 2;
        int x = left + 10, w = wide - 20, half = (w - 6) / 2;
        addRenderableWidget(new Ui.Toggle(x, 32, half, L.t("Sound alert"), s.chat.mentionAlert, () -> {
            s.chat.mentionAlert = !s.chat.mentionAlert;
            rebuildWidgets();
        }).tip(L.t("A sound when another player writes your name or one of your words in the chat.")));
        addRenderableWidget(new Ui.Toggle(x + half + 6, 32, half, L.t("My name"), s.chat.mentionName, () -> {
            s.chat.mentionName = !s.chat.mentionName;
            rebuildWidgets();
        }));
        String sound = Sfx.chosen(Sfx.Slot.MENTION);
        addRenderableWidget(new Ui.Btn(x, 54, half, L.t("Sound"), Sfx.name(sound), () -> {
            List<String> all = Sfx.choices();
            String next = all.get((all.indexOf(sound) + 1) % all.size());
            Sfx.choose(Sfx.Slot.MENTION, next);
            Sfx.preview(Sfx.Slot.MENTION, next);
            rebuildWidgets();
        }).tip(L.t("Click: next sound. Menu > My style > Themes, sounds, icons.")));
        addRenderableWidget(new Ui.Btn(x + half + 6, 54, half, L.t("Listen"), "",
                () -> Sfx.preview(Sfx.Slot.MENTION, Sfx.chosen(Sfx.Slot.MENTION))));

        box = Ui.input(x + 1, 91, w - 82, 14, L.t("New word"), MentionLogic.MAX_LENGTH);
        box.setHint(Ui.text(L.t("A word, a name, a boss...")));
        box.setValue(typed);
        box.setResponder(v -> typed = v);
        addRenderableWidget(box);
        addRenderableWidget(new Ui.Btn(x + w - 74, 89, 74, L.t("Add"), "", this::add));
        setInitialFocus(box);

        top = 116;
        rows = Math.max(1, (height - top - 34) / ROW);
        scroll = Math.max(0, Math.min(scroll, lines() - rows));
        addRenderableWidget(new Ui.Btn(width / 2 - 60, height - 26, 120, L.t("Back"), "", this::onClose));
    }

    private static int lines() {
        return (Settings.get().chat.mentionWords.size() + COLUMNS - 1) / COLUMNS;
    }

    private void add() {
        if (!MentionLogic.add(Settings.get().chat.mentionWords, typed)) return;
        // Adding a word means wanting to hear it.
        Settings.get().chat.mentionAlert = true;
        typed = "";
        scroll = lines();
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (getFocused() == box && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            add();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int cell() {
        return (wide - 26) / COLUMNS;
    }

    /** Word under the mouse, or -1. */
    private int hovered(double mx, double my) {
        int row = (int) Math.floor((my - top) / ROW), column = (int) Math.floor((mx - left - 10) / cell());
        if (row < 0 || row >= rows || column < 0 || column >= COLUMNS) return -1;
        int at = (row + scroll) * COLUMNS + column;
        return at < Settings.get().chat.mentionWords.size() ? at : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int at = hovered(mouseX, mouseY);
        if (button != 0 || at < 0) return false;
        Sfx.click();
        Settings.get().chat.mentionWords.remove(at);
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), lines() - rows));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, 2, wide, height - 4);
        Ui.banner(g, width / 2, 7, 200, L.t("Chat sound alert"));
        List<String> words = Settings.get().chat.mentionWords;
        Ui.draw(g, L.t("My words") + " (" + words.size() + "/" + MentionLogic.MAX_WORDS + ")", left + 11, 78, Ui.LABEL);
        if (words.isEmpty()) Ui.draw(g, L.t("None yet. Whole words only, capitals and accents do not matter."), left + 11, top + 3, Ui.MUTED);
        int hover = hovered(mouseX, mouseY), cell = cell();
        for (int i = 0; i < rows * COLUMNS && i + scroll * COLUMNS < words.size(); i++) {
            int at = i + scroll * COLUMNS, x = left + 10 + i % COLUMNS * cell, y = top + i / COLUMNS * ROW;
            g.fill(x, y, x + cell - 4, y + ROW - 2, at == hover ? Ui.ORANGE_DARK : Ui.ROW);
            Ui.draw(g, words.get(at), x + 5, y + 3, Ui.TEXT);
            if (at == hover) {
                String remove = L.t("Remove");
                Ui.draw(g, remove, x + cell - 9 - Ui.width(remove), y + 3, Ui.VALUE);
            }
        }
        Ui.scrollbar(g, left + wide - 12, top, rows * ROW, scroll * ROW, (lines() - rows) * ROW);
    }
}
