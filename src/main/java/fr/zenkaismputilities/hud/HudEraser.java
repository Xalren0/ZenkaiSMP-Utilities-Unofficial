package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.core.Settings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Erases the small drawings located in an area, whichever mod draws them. */
public final class HudEraser {
    private HudEraser() {}

    /** True during our own drawing, which is never erased. */
    private static boolean own;
    /** Becomes true as soon as the game calls our hook. */
    private static boolean hooked;
    /** True while the game draws its interface, even behind an open screen. */
    private static boolean inHud;

    /** Starts one of our drawings. The answer goes back to endOwn, so that a drawing can hold another one. */
    public static boolean beginOwn() {
        boolean before = own;
        own = true;
        return before;
    }

    public static void endOwn(boolean before) {
        own = before;
    }

    public static void inHud(boolean drawing) {
        inHud = drawing;
    }

    public static boolean hooked() {
        return hooked;
    }

    /** Area of the small flight icon, to the right of where the hotbar is. */
    private static final HudSettings.Zone FLIGHT = new HudSettings.Zone(0.5, 1, 92, -22, 24, 22);
    /** Reused for each draw, to allocate nothing. */
    private static final Vector3f A = new Vector3f(), B = new Vector3f();

    public static List<HudSettings.Zone> zones() {
        Settings s = Settings.get();
        List<HudSettings.Zone> list = new ArrayList<>(s.hud.zones);
        if (s.hud.hideFlightIcon) list.add(FLIGHT);
        return list;
    }

    /** False: nothing to erase or measure. */
    private static boolean watching() {
        hooked = true;
        if (own) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && (HudPreview.on() || erasing(mc));
    }

    private static boolean erasing(Minecraft mc) {
        Screen screen = mc.screen;
        if (!inHud && screen != null && !(screen instanceof ChatScreen)) return false;
        Settings s = Settings.get();
        return !s.hud.zones.isEmpty() || s.hud.hideFlightIcon;
    }

    /** A text is only inside an area when its start is: its width, longer to compute, is only requested afterwards. */
    public static boolean starts(Matrix4f pose, float x, float y) {
        if (!watching()) return false;
        if (HudPreview.on()) return true;
        pose.transformPosition(A.set(x, y, 0));
        return covered(Minecraft.getInstance(), A.x, A.y, A.x, A.y);
    }

    public static boolean erases(Matrix4f pose, float x1, float y1, float x2, float y2) {
        if (!watching()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (HudPreview.on()) {
            HudPreview.grow(pose, x1, y1, x2, y2);
            if (!erasing(mc)) return false;
        }
        pose.transformPosition(A.set(x1, y1, 0));
        pose.transformPosition(B.set(x2, y2, 0));
        float left = Math.min(A.x, B.x), right = Math.max(A.x, B.x);
        float top = Math.min(A.y, B.y), bottom = Math.max(A.y, B.y);
        return covered(mc, left, top, right, bottom);
    }

    private static boolean covered(Minecraft mc, float left, float top, float right, float bottom) {
        Settings s = Settings.get();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        for (int i = 0; i < s.hud.zones.size(); i++) {
            if (inside(s.hud.zones.get(i), w, h, left, top, right, bottom)) return true;
        }
        return s.hud.hideFlightIcon && inside(FLIGHT, w, h, left, top, right, bottom);
    }

    private static boolean inside(HudSettings.Zone z, int w, int h, float left, float top, float right, float bottom) {
        double zx = z.ax * w + z.x, zy = z.ay * h + z.y;
        return left >= zx - 0.5 && right <= zx + z.w + 0.5 && top >= zy - 0.5 && bottom <= zy + z.h + 0.5;
    }
}
