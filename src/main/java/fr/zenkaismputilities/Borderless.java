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
        } else if (applied && ++ticks >= 20) {
            ticks = 0;
            check(window);
        }
    }

    private static int ticks, tries, wantX, wantY, wantW, wantH;

    /**
     * Windows peut changer la fenêtre dans notre dos (zoom de l'écran, réveil, autre résolution). À la taille exacte de l'écran, le
     * pilote passe en plein écran exclusif : écran noir au retour et couleurs faussées. On la remet, trois essais au plus.
     */
    private static void check(long window) {
        if (GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE) return;
        int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
        GLFW.glfwGetWindowPos(window, x, y);
        GLFW.glfwGetWindowSize(window, w, h);
        place(x[0], y[0], w[0], h[0], appliedHdr);
        if (x[0] == wantX && y[0] == wantY && w[0] == wantW && h[0] == wantH) {
            tries = 0;
        } else if (++tries <= 3) {
            if (GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE) GLFW.glfwRestoreWindow(window);
            put(window);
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

        if (!place(oldX, oldY, oldW, oldH, hdr)) return;
        put(window);
        applied = true;
        appliedHdr = hdr;
        tries = 0;
    }

    private static void put(long window) {
        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowPos(window, wantX, wantY);
        GLFW.glfwSetWindowSize(window, wantW, wantH);
    }

    /** Place voulue : l'écran qui contient la plus grande partie de ce rectangle. Faux si aucun écran n'est lisible. */
    private static boolean place(int x, int y, int w, int h, boolean hdr) {
        PointerBuffer monitors = GLFW.glfwGetMonitors();
        if (monitors == null) return false;
        int bx = 0, by = 0, bw = 0, bh = 0;
        long best = -1;
        for (int i = 0; i < monitors.limit(); i++) {
            long monitor = monitors.get(i);
            GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
            if (mode == null) continue;
            int[] mx = new int[1], my = new int[1];
            GLFW.glfwGetMonitorPos(monitor, mx, my);
            long overlapW = Math.max(0, Math.min(x + w, mx[0] + mode.width()) - Math.max(x, mx[0]));
            long overlapH = Math.max(0, Math.min(y + h, my[0] + mode.height()) - Math.max(y, my[0]));
            if (overlapW * overlapH > best) {
                best = overlapW * overlapH;
                bx = mx[0];
                by = my[0];
                bw = mode.width();
                bh = mode.height();
            }
        }
        if (bw == 0) return false;
        wantX = bx;
        wantY = by;
        wantW = bw;
        wantH = bh + (hdr ? 1 : 0);
        return true;
    }

    private static void restore(long window) {
        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
        GLFW.glfwSetWindowSize(window, oldW, oldH);
        GLFW.glfwSetWindowPos(window, oldX, oldY);
        if (oldMaximized) GLFW.glfwMaximizeWindow(window);
        applied = false;
    }
}
