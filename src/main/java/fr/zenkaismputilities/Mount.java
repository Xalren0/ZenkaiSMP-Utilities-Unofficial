package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Nimbus et autres montures : on n'en descend que si le joueur appuie vraiment sur la touche, en jeu. Quand un menu se ferme, le jeu relit
 * les touches tenues : une majuscule en cours d'écriture dans le chat faisait descendre le joueur en plein vol.
 */
public final class Mount {
    private Mount() {}

    /** L'appui dure quelques ticks, pour que le serveur le voie même s'il est très court. */
    private static final int HOLD = 3;

    private static boolean armed;
    private static int press;

    private static boolean riding(Minecraft mc) {
        return mc.player != null && mc.player.isPassenger();
    }

    private static void pressed(Minecraft mc) {
        if (mc.screen != null || !riding(mc)) return;
        armed = true;
        press = HOLD;
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyShift.matches(event.getKey(), event.getScanCode())) return;
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(mc);
        else if (event.getAction() == GLFW.GLFW_RELEASE) armed = false;
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyShift.matchesMouse(event.getButton())) return;
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(mc);
        else armed = false;
    }

    /** Avant DragonMineZ et nos trajets, qui peuvent encore bloquer la touche. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMove(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player) return;
        if (!riding(mc)) {
            armed = false;
            press = 0;
            return;
        }
        if (mc.screen != null) armed = false;
        event.getInput().shiftKeyDown = press > 0 || armed && event.getInput().shiftKeyDown;
        if (press > 0) press--;
    }
}
