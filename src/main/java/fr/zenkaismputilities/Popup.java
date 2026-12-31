package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import fr.zenkaismputilities.mixin.ChatScreenAccess;
import org.lwjgl.glfw.GLFW;

/** Petite question au milieu de l'écran. Ouverte par-dessus le chat, elle garde le message en cours et rend le chat en se fermant. */
abstract class Popup extends ZScreen {
    /** Le joueur cliquait peut-être déjà : ses premiers clics ne comptent pas. */
    private static final long SHIELD_MS = 350;

    final long opened = System.currentTimeMillis();
    /** Message en cours d'écriture ; null : le chat n'était pas ouvert. */
    private String draft;

    Popup(String title) {
        super(title);
    }

    /** Aucun écran, ou seulement le chat : une question ou un automatisme peut passer. */
    static boolean room(Minecraft mc) {
        return mc.screen == null || chatting(mc.screen);
    }

    /** Le chat du jeu, pas les écrans qui en héritent (lit, commandes). */
    static boolean chatting(Screen screen) {
        return screen != null && screen.getClass() == ChatScreen.class;
    }

    static void show(Minecraft mc, Popup popup) {
        if (chatting(mc.screen)) popup.draft = ((ChatScreenAccess) mc.screen).zenkaismp$input().getValue();
        mc.setScreen(popup);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(draft == null ? null : new ChatScreen(draft));
    }

    /** Le joueur écrivait : ses lettres continuent dans son message, sans toucher à la question. */
    @Override
    public boolean charTyped(char letter, int modifiers) {
        if (draft == null || !net.minecraft.SharedConstants.isAllowedChatCharacter(letter)) return super.charTyped(letter, modifiers);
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
