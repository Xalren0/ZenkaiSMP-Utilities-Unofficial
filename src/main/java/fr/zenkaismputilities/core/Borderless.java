package fr.zenkaismputilities.core;

import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * Borderless window. In HDR compatible mode, it is one pixel taller than the screen: the driver does not turn it into exclusive
 * fullscreen and Windows keeps its HDR display.
 */
public final class Borderless {
    private Borderless() {}

    private static boolean applied, appliedHdr;
    private static int oldX, oldY, oldW, oldH;
    private static boolean oldMaximized;

    /** Called on every tick: makes the window match the setting. */
    public static void update() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        long window = mc.getWindow().getWindow();
        if (mc.getWindow().isFullscreen()) {
            // F11: the game is left in charge, borderless comes back afterwards.
            if (applied) {
                GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
                applied = false;
            }
            return;
        }
        if (s.general.borderless && (!applied || appliedHdr != s.general.borderlessHdr)) {
            apply(window, s.general.borderlessHdr);
        } else if (!s.general.borderless && applied) {
            restore(window);
        } else if (applied && ++ticks >= 20) {
            ticks = 0;
            check(window);
        }
    }

    private static int ticks, tries, wantX, wantY, wantW, wantH;

    /**
     * Windows may change the window behind our back (display scaling, wake-up, other resolution). At the exact size of the screen, the
     * driver switches to exclusive fullscreen: black screen on return and wrong colours. We put it back, three attempts at most.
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

    /** From the menu: leaves classic fullscreen first. */
    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        Settings s = Settings.get();
        s.general.borderless = !s.general.borderless;
        if (s.general.borderless && mc.getWindow().isFullscreen()) {
            mc.getWindow().toggleFullScreen();
            mc.options.fullscreen().set(false);
            mc.options.save();
        }
    }

    /** For a yes/no choice: does nothing when it is already the case. */
    public static void set(boolean on) {
        if (Settings.get().general.borderless != on) toggle();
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

    /** Wanted place: the screen holding the largest part of this rectangle. False when no screen can be read. */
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
