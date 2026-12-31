package fr.zenkaismputilities.combat;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Nimbus and other mounts: the player only gets off by really pressing the key, in play. When a menu closes, the game reads the held keys
 * again: a capital letter being typed in the chat made the player fall off in mid-flight.
 */
public final class Mount {
    private Mount() {}

    /** The press lasts a few ticks, so that the server sees it even when very short. */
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

    /** Before DragonMineZ and our travels, which may still block the key. */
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
