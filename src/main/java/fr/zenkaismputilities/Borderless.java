package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * Fenêtre sans bordure. En mode compatible HDR, elle dépasse l'écran d'un pixel en hauteur :
 * le pilote ne la transforme pas en plein écran exclusif et Windows garde son affichage HDR.
 */
public final class Borderless {
    private Borderless() {}

    private static boolean applied, appliedHdr;
    private static int oldX, oldY, oldW, oldH;
    private static boolean oldMaximized;

    /** Appelé à chaque tick : fait correspondre la fenêtre au réglage. */
    public static void update() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        long window = mc.getWindow().getWindow();
        if (mc.getWindow().isFullscreen()) {
            // F11 : on laisse le jeu gérer, le sans bordure revient ensuite.
            if (applied) {
                GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
                applied = false;
            }
            return;
        }
        if (s.borderless && (!applied || appliedHdr != s.borderlessHdr)) {
            apply(window, s.borderlessHdr);
        } else if (!s.borderless && applied) {
            restore(window);
        }
    }

    /** Depuis le menu : quitte d'abord le plein écran classique. */
    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        s.borderless = !s.borderless;
        if (s.borderless && mc.getWindow().isFullscreen()) {
            mc.getWindow().toggleFullScreen();
            mc.options.fullscreen().set(false);
            mc.options.save();
        }
    }

    /** Pour un choix oui/non : ne fait rien si c'est déjà le cas. */
    public static void set(boolean on) {
        if (Settings.get().borderless != on) toggle();
    }

    private static void apply(long window, boolean hdr) {
        if (!applied) {
            int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
            oldMaximized = GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE;
            if (oldMaximized) GLFW.glfwRestoreWindow(window);
            GLFW.glfwGetWindowPos(window, x, y);
            GLFW.glfwGetWindowSize(window, w, h);
            oldX = x[0];
            oldY = y[0];
            oldW = w[0];
            oldH = h[0];
        }

        // Écran qui contient la plus grande partie de la fenêtre.
        PointerBuffer monitors = GLFW.glfwGetMonitors();
        if (monitors == null) return;
        int bx = 0, by = 0, bw = 0, bh = 0;
        long best = -1;
        for (int i = 0; i < monitors.limit(); i++) {
            long monitor = monitors.get(i);
            GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
            if (mode == null) continue;
            int[] mx = new int[1], my = new int[1];
            GLFW.glfwGetMonitorPos(monitor, mx, my);
            long overlapW = Math.max(0, Math.min(oldX + oldW, mx[0] + mode.width()) - Math.max(oldX, mx[0]));
            long overlapH = Math.max(0, Math.min(oldY + oldH, my[0] + mode.height()) - Math.max(oldY, my[0]));
            if (overlapW * overlapH > best) {
                best = overlapW * overlapH;
                bx = mx[0];
                by = my[0];
                bw = mode.width();
                bh = mode.height();
            }
        }
        if (bw == 0) return;
        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowPos(window, bx, by);
        GLFW.glfwSetWindowSize(window, bw, bh + (hdr ? 1 : 0));
        applied = true;
        appliedHdr = hdr;
    }

    private static void restore(long window) {
        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
        GLFW.glfwSetWindowSize(window, oldW, oldH);
        GLFW.glfwSetWindowPos(window, oldX, oldY);
        if (oldMaximized) GLFW.glfwMaximizeWindow(window);
        applied = false;
    }
}
