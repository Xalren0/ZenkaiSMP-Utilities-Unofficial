package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Efface les petits dessins situés dans une zone, quel que soit le mod qui les trace. */
public final class HudEraser {
    private HudEraser() {}

    /** Vrai pendant nos propres dessins. */
    public static boolean drawingOwn;
    /** Passe à vrai dès que le jeu appelle notre crochet. */
    public static boolean hooked;
    public static boolean inHud;

    /** Zone de la petite icône de vol, à droite de l'emplacement de la barre 1-9. */
    private static final Settings.Zone FLIGHT = new Settings.Zone(0.5, 1, 92, -22, 24, 22);
    /** Réutilisés à chaque dessin, pour ne rien allouer. */
    private static final Vector3f A = new Vector3f(), B = new Vector3f();

    public static List<Settings.Zone> zones() {
        Settings s = Settings.get();
        List<Settings.Zone> list = new ArrayList<>(s.zones);
        if (s.hideFlightIcon) list.add(FLIGHT);
        return list;
    }

    /** Faux : rien à effacer ni à mesurer. */
    private static boolean watching() {
        hooked = true;
        if (drawingOwn) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && (HudPreview.on || erasing(mc));
    }

    private static boolean erasing(Minecraft mc) {
        Screen screen = mc.screen;
        if (!inHud && screen != null && !(screen instanceof ChatScreen)) return false;
        Settings s = Settings.get();
        return !s.zones.isEmpty() || s.hideFlightIcon;
    }

    /** Un texte ne tient dans une zone que si son début y est : sa largeur, plus longue à calculer, n'est demandée qu'ensuite. */
    public static boolean starts(Matrix4f pose, float x, float y) {
        if (!watching()) return false;
        if (HudPreview.on) return true;
        pose.transformPosition(A.set(x, y, 0));
        return covered(Minecraft.getInstance(), A.x, A.y, A.x, A.y);
    }

    public static boolean erases(Matrix4f pose, float x1, float y1, float x2, float y2) {
        if (!watching()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (HudPreview.on) {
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
        for (int i = 0; i < s.zones.size(); i++) {
            if (inside(s.zones.get(i), w, h, left, top, right, bottom)) return true;
        }
        return s.hideFlightIcon && inside(FLIGHT, w, h, left, top, right, bottom);
    }

    private static boolean inside(Settings.Zone z, int w, int h, float left, float top, float right, float bottom) {
        double zx = z.ax * w + z.x, zy = z.ay * h + z.y;
        return left >= zx - 0.5 && right <= zx + z.w + 0.5 && top >= zy - 0.5 && bottom <= zy + z.h + 0.5;
    }
}
