package fr.zenkaismputilities.camera;

import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.Minecraft;

/** Held zoom, like OptiFine's: narrower field of view and softer mouse. */
public final class Zoom {
    private Zoom() {}

    public static final double MIN = 2, MAX = 10;

    private static double factor = 1;
    private static long last;
    private static boolean on, smoothBefore;

    /** Once per frame, before the view is computed. */
    public static void frame(Minecraft mc) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1.0e9);
        last = now;
        boolean wanted = mc.player != null && mc.screen == null && !PhotoMode.active() && ClientEvents.held(ClientEvents.LOOK);
        if (wanted != on) {
            on = wanted;
            if (on) smoothBefore = mc.options.smoothCamera;
            mc.options.smoothCamera = on || smoothBefore;
        }
        double target = on ? Settings.get().zoomPower : 1;
        factor += (target - factor) * (1 - Math.exp(-30 * dt));
        if (Math.abs(target - factor) < 0.005) factor = target;
    }

    public static double apply(double fov) {
        return factor == 1 ? fov : fov / factor;
    }
}
