package fr.zenkaismputilities.render.fast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.junit.Test;

public class HiddenFacesTest {
    /** Same answer as a graphics card, which counts the corners on the screen, on random faces and with the swing of the camera. */
    @Test
    public void sameAsTheCard() {
        Random r = new Random(28);
        HiddenFaces hidden = new HiddenFaces();
        int back = 0, drawn = 0;
        for (int n = 0; n < 200_000; n++) {
            Matrix4f m = new Matrix4f().perspective(0.5f + r.nextFloat() * 1.8f, 1.2f + r.nextFloat(), 0.05f, 500)
                    .translate(r.nextFloat() * 0.2f - 0.1f, r.nextFloat() * 0.2f - 0.1f, 0).rotateZ(r.nextFloat() * 0.1f);
            hidden.eye(m);
            Vector3f at = new Vector3f(r.nextFloat() * 20 - 10, r.nextFloat() * 20 - 10, -1 - r.nextFloat() * 40);
            Vector3f u = new Vector3f(r.nextFloat() - 0.5f, r.nextFloat() - 0.5f, r.nextFloat() - 0.5f).mul(0.3f);
            Vector3f v = new Vector3f(r.nextFloat() - 0.5f, r.nextFloat() - 0.5f, r.nextFloat() - 0.5f).mul(0.3f);
            Vector3f b = new Vector3f(at).add(u), c = new Vector3f(b).add(v), d = new Vector3f(at).add(v);
            boolean away = hidden.back(at.x, at.y, at.z, b.x, b.y, b.z, c.x, c.y, c.z, d.x, d.y, d.z);
            if (!away) continue;
            back++;
            if (front(m, at, b, c) || front(m, at, c, d)) drawn++;
        }
        assertEquals(0, drawn);
        assertTrue("half of the faces are skipped: " + back, back > 90_000);
    }

    private static boolean front(Matrix4f m, Vector3f a, Vector3f b, Vector3f c) {
        Vector4f p = m.transform(new Vector4f(a, 1)), q = m.transform(new Vector4f(b, 1)), s = m.transform(new Vector4f(c, 1));
        if (p.w <= 0 || q.w <= 0 || s.w <= 0) return false;
        double x0 = p.x / p.w, y0 = p.y / p.w, x1 = q.x / q.w, y1 = q.y / q.w, x2 = s.x / s.w, y2 = s.y / s.w;
        return (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0) > 0;
    }

    /** Menus have no eye: every face stays. */
    @Test
    public void flatProjection() {
        HiddenFaces hidden = new HiddenFaces();
        hidden.eye(new Matrix4f().ortho(0, 100, 100, 0, 1, 1000));
        assertFalse(hidden.back(0, 0, -5, 0, 1, -5, 1, 1, -5, 1, 0, -5));
        assertFalse(hidden.back(0, 0, -5, 1, 0, -5, 1, 1, -5, 0, 1, -5));
    }
}
