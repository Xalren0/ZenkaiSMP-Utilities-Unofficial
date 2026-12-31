package fr.zenkaismputilities.ui;

import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Base of the screens: closes with the menu key, does not pause the game, saves. */
public abstract class ZScreen extends Screen {
    protected ZScreen(String title) {
        super(Ui.text(title));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // During text input, the 9 must be written instead of closing.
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

    /** Opened from the main menu: nothing behind the screen, it needs a background. */
    protected void backdrop(GuiGraphics g) {
        if (minecraft.level == null) g.fill(0, 0, width, height, 0xFF0C0A14);
    }

    protected void open(Screen screen) {
        minecraft.setScreen(screen);
    }
}
