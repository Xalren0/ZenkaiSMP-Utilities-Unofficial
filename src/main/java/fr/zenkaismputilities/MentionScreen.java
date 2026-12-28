package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Alerte sonore du chat : son pseudo, ses mots, et le son joué. */
public final class MentionScreen extends ZScreen {
    private static final int ROW = 16, COLUMNS = 2;

    private final Screen back;
    private String typed = "";
    private EditBox box;
    private int left, wide, top, rows, scroll;

    public MentionScreen(Screen back) {
        super(L.t("Chat sound alert", "Alerte sonore du chat"));
        this.back = back;
    }

    static String state() {
        Settings s = Settings.get();
        return "" + ((s.mentionName ? 1 : 0) + s.mentionWords.size());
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
        addRenderableWidget(new Ui.Toggle(x, 32, half, L.t("Sound alert", "Alerte sonore"), s.mentionAlert, () -> {
            s.mentionAlert = !s.mentionAlert;
            rebuildWidgets();
        }).tip(L.t("A sound when another player writes your name or one of your words in the chat.",
                "Un son quand un autre joueur écrit ton pseudo ou un de tes mots dans le chat.")));
        addRenderableWidget(new Ui.Toggle(x + half + 6, 32, half, L.t("My name", "Mon pseudo"), s.mentionName, () -> {
            s.mentionName = !s.mentionName;
            rebuildWidgets();
        }));
        String sound = Sfx.chosen(Sfx.Slot.MENTION);
        addRenderableWidget(new Ui.Btn(x, 54, half, L.t("Sound", "Son"), Sfx.name(sound), () -> {
            List<String> all = Sfx.choices();
            String next = all.get((all.indexOf(sound) + 1) % all.size());
            Sfx.choose(Sfx.Slot.MENTION, next);
            Sfx.preview(Sfx.Slot.MENTION, next);
            rebuildWidgets();
        }).tip(L.t("Click: next sound. The whole list is in Customize > Sounds.", "Clic : son suivant. La liste entière est dans Personnalisation > Sons.")));
        addRenderableWidget(new Ui.Btn(x + half + 6, 54, half, L.t("Listen", "Écouter"), "",
                () -> Sfx.preview(Sfx.Slot.MENTION, Sfx.chosen(Sfx.Slot.MENTION))));

        box = Ui.input(x + 1, 91, w - 82, 14, L.t("New word", "Nouveau mot"), MentionLogic.MAX_LENGTH);
        box.setHint(Ui.text(L.t("A word, a name, a boss...", "Un mot, un pseudo, un boss...")));
        box.setValue(typed);
        box.setResponder(v -> typed = v);
        addRenderableWidget(box);
        addRenderableWidget(new Ui.Btn(x + w - 74, 89, 74, L.t("Add", "Ajouter"), "", this::add));
        setInitialFocus(box);

        top = 116;
        rows = Math.max(1, (height - top - 34) / ROW);
        scroll = Math.max(0, Math.min(scroll, lines() - rows));
        addRenderableWidget(new Ui.Btn(width / 2 - 60, height - 26, 120, L.t("Back", "Retour"), "", this::onClose));
    }

    private static int lines() {
        return (Settings.get().mentionWords.size() + COLUMNS - 1) / COLUMNS;
    }

    private void add() {
        if (!MentionLogic.add(Settings.get().mentionWords, typed)) return;
        // Ajouter un mot veut dire qu'on veut l'entendre.
        Settings.get().mentionAlert = true;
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

    /** Mot sous la souris, ou -1. */
    private int hovered(double mx, double my) {
        int row = (int) Math.floor((my - top) / ROW), column = (int) Math.floor((mx - left - 10) / cell());
        if (row < 0 || row >= rows || column < 0 || column >= COLUMNS) return -1;
        int at = (row + scroll) * COLUMNS + column;
        return at < Settings.get().mentionWords.size() ? at : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int at = hovered(mouseX, mouseY);
        if (button != 0 || at < 0) return false;
        Sfx.click();
        Settings.get().mentionWords.remove(at);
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
        Ui.banner(g, width / 2, 7, 200, L.t("Chat sound alert", "Alerte sonore du chat"));
        List<String> words = Settings.get().mentionWords;
        Ui.draw(g, L.t("My words", "Mes mots") + " (" + words.size() + "/" + MentionLogic.MAX_WORDS + ")", left + 11, 78, Ui.LABEL);
        if (words.isEmpty()) Ui.draw(g, L.t("None yet. Whole words only, capitals and accents do not matter.",
                "Aucun pour l'instant. Mots entiers, majuscules et accents sans importance."), left + 11, top + 3, Ui.MUTED);
        int hover = hovered(mouseX, mouseY), cell = cell();
        for (int i = 0; i < rows * COLUMNS && i + scroll * COLUMNS < words.size(); i++) {
            int at = i + scroll * COLUMNS, x = left + 10 + i % COLUMNS * cell, y = top + i / COLUMNS * ROW;
            g.fill(x, y, x + cell - 4, y + ROW - 2, at == hover ? Ui.ORANGE_DARK : Ui.ROW);
            Ui.draw(g, words.get(at), x + 5, y + 3, Ui.TEXT);
            if (at == hover) {
                String remove = L.t("Remove", "Retirer");
                Ui.draw(g, remove, x + cell - 9 - Ui.width(remove), y + 3, Ui.VALUE);
            }
        }
        Ui.scrollbar(g, left + wide - 12, top, rows * ROW, scroll * ROW, (lines() - rows) * ROW);
    }
}
