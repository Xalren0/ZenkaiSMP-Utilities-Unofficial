package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Base des écrans : se ferme avec la touche du menu, ne met pas en pause, enregistre. */
public abstract class ZScreen extends Screen {
    protected ZScreen(String title) {
        super(Ui.text(title));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Pendant la saisie de texte, le 9 doit s'écrire au lieu de fermer.
        boolean typing = getFocused() instanceof EditBox;
        if (!typing && ClientEvents.MENU.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        Settings.get().save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Ouvert depuis le menu principal : rien derrière l'écran, il lui faut un fond. */
    protected void backdrop(GuiGraphics g) {
        if (minecraft.level == null) g.fill(0, 0, width, height, 0xFF0C0A14);
    }

    protected void open(Screen screen) {
        minecraft.setScreen(screen);
    }
}
