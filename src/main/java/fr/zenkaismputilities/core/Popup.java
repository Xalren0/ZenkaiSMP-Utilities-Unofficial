package fr.zenkaismputilities.core;

import fr.zenkaismputilities.mixin.ChatScreenAccess;
import fr.zenkaismputilities.ui.ZScreen;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/**
 * Small question in the middle of the screen. Opened over the chat, it keeps the message being written and gives the chat back on
 * closing.
 */
public abstract class Popup extends ZScreen {
    /** The player may already have been clicking: their first clicks do not count. */
    private static final long SHIELD_MS = 350;

    protected final long opened = System.currentTimeMillis();
    /** Message being written; null: the chat was not open. */
    private String draft;

    protected Popup(String title) {
        super(title);
    }

    /** No screen, or only the chat: a question or an automatic action may go on. */
    public static boolean room(Minecraft mc) {
        return mc.screen == null || chatting(mc.screen);
    }

    /** The game chat, not the screens that extend it (bed, commands). */
    public static boolean chatting(Screen screen) {
        return screen != null && screen.getClass() == ChatScreen.class;
    }

    public static void show(Minecraft mc, Popup popup) {
        if (chatting(mc.screen)) popup.draft = ((ChatScreenAccess) mc.screen).zenkaismp$input().getValue();
        mc.setScreen(popup);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(draft == null ? null : new ChatScreen(draft));
    }

    /** The player was writing: their letters continue in their message, without touching the question. */
    @Override
    public boolean charTyped(char letter, int modifiers) {
        if (draft == null || !SharedConstants.isAllowedChatCharacter(letter)) return super.charTyped(letter, modifiers);
        if (draft.length() < 256) draft += letter;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (draft == null || keyCode == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(keyCode, scanCode, modifiers);
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !draft.isEmpty()) draft = draft.substring(0, draft.length() - 1);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return System.currentTimeMillis() - opened < SHIELD_MS || super.mouseClicked(mouseX, mouseY, button);
    }
}
