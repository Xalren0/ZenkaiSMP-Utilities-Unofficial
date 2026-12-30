package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Glisser un onglet ou une carte à la souris. Un clic sans bouger ouvre, comme avant. */
final class MenuDrag {
    /** Un onglet à l'écran, et sa place dans sa catégorie. */
    record Place(int id, int group, int at, int x, int y, int w, int h) {
        private boolean has(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static final int SLACK = 4;
    private final List<Place> places = new ArrayList<>();
    private Place held;
    private double fromX, fromY;
    private boolean moving;

    void clear() {
        places.clear();
        held = null;
        moving = false;
    }

    void add(Place place) {
        places.add(place);
    }

    boolean press(double mx, double my) {
        held = null;
        moving = false;
        for (Place place : places) if (place.has(mx, my)) held = place;
        fromX = mx;
        fromY = my;
        return held != null;
    }

    boolean drag(double mx, double my) {
        if (held != null && Math.hypot(mx - fromX, my - fromY) > SLACK) moving = true;
        return held != null;
    }

    /** Onglet cliqué sans avoir bougé, ou -1. À lire avant drop(). */
    int clicked() {
        return held == null || moving ? -1 : held.id;
    }

    /** Le nouvel ordre si l'onglet a changé de place, sinon null. */
    List<List<Integer>> drop(double mx, double my, List<List<Integer>> groups) {
        Place place = held, target = moving ? nearest(mx, my) : null;
        held = null;
        moving = false;
        if (target == null) return null;
        List<List<Integer>> next = MenuLogic.move(groups, place.id, target.group, target.at + (after(target, mx) ? 1 : 0));
        return next.equals(groups) ? null : next;
    }

    private static boolean after(Place place, double mx) {
        return mx >= place.x + place.w / 2.0;
    }

    private Place nearest(double mx, double my) {
        Place best = null;
        double least = Double.MAX_VALUE;
        for (Place place : places) {
            double distance = Math.hypot(mx - place.x - place.w / 2.0, my - place.y - place.h / 2.0);
            if (distance < least) {
                least = distance;
                best = place;
            }
        }
        // Lâché loin de tout : rien ne bouge.
        return best == null || least > Math.max(best.w, best.h) * 2.5 ? null : best;
    }

    /** L'icône sous la souris, et un trait là où elle ira. */
    void draw(GuiGraphics g, int mouseX, int mouseY, String icon) {
        if (!moving) return;
        g.pose().pushPose();
        // Au-dessus des objets dessinés sur les cartes.
        g.pose().translate(0, 0, 400);
        Place target = nearest(mouseX, mouseY);
        if (target != null) {
            int x = after(target, mouseX) ? target.x + target.w + 1 : target.x - 3;
            g.fill(x - 1, target.y - 2, x + 3, target.y + target.h + 2, 0xFF000000);
            g.fill(x, target.y - 1, x + 2, target.y + target.h + 1, Ui.ORANGE_LIGHT);
        }
        Ui.drawIcon(g, icon, mouseX - 8, mouseY - 8);
        g.pose().popPose();
    }

    int held() {
        return held == null ? -1 : held.id;
    }
}
