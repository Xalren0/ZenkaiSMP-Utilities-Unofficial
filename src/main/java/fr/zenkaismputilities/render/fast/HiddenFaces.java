package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.ShaderView;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * Faces of an item turned away from the camera. The graphics card throws them away after receiving them, and they are half of a closed
 * shape: they are no longer written, copied nor sorted. The test is the one of the card, with a margin: a face seen from the side stays.
 */
public final class HiddenFaces {
    private static final Map<RenderType, Boolean> ONE_SIDED = new IdentityHashMap<>();
    private static final Matrix4f VIEW = new Matrix4f();
    /** Everything is written, to compare the pictures. */
    private static boolean off;
    private static VertexConsumer consumer;
    private static RenderType type;

    /** Position of the eye among the vertices, and direction in which the card counts the corners. 0: every face is kept. */
    float x, y, z, side;

    /** The game gives this buffer to the item it is about to draw. */
    public static void buffer(VertexConsumer given, RenderType kind) {
        consumer = given;
        type = kind;
    }

    /** On the game thread, right before the item is handed over. */
    void prepare(VertexConsumer writer) {
        side = 0;
        // The shadows of a shader are drawn with both sides.
        if (off || writer != consumer || type == null || !ONE_SIDED.computeIfAbsent(type, HiddenFaces::oneSided)
                || ShaderView.shadows()) return;
        eye(VIEW.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()));
    }

    private static boolean oneSided(RenderType type) {
        return type.mode().asGLMode == 7 && type.toString().contains("cull[true]");
    }

    /** The point that this projection sends nowhere. A flat projection (menus) has none: every face is kept. */
    void eye(Matrix4f m) {
        side = 0;
        double a = m.m00(), b = m.m10(), c = m.m20(), d = m.m01(), e = m.m11(), f = m.m21(), g = m.m03(), h = m.m13(), i = m.m23();
        double all = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
        if (!(Math.abs(all) > 1e-6)) return;
        double r = -m.m30(), s = -m.m31(), t = -m.m33();
        x = (float) ((r * (e * i - f * h) - b * (s * i - f * t) + c * (s * h - e * t)) / all);
        y = (float) ((a * (s * i - f * t) - r * (d * i - f * g) + c * (d * t - s * g)) / all);
        z = (float) ((a * (e * t - s * h) - b * (d * t - s * g) + r * (d * h - e * g)) / all);
        side = all > 0 ? 1 : -1;
    }

    /** True when both triangles of this face, already placed, turn their back to the eye. */
    boolean back(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3) {
        return side != 0 && away(x0, y0, z0, x1, y1, z1, x2, y2, z2) && away(x0, y0, z0, x2, y2, z2, x3, y3, z3);
    }

    private boolean away(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2) {
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0, bx = x2 - x0, by = y2 - y0, bz = z2 - z0, ex = x0 - x, ey = y0 - y, ez = z0 - z;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float seen = (nx * ex + ny * ey + nz * ez) * side;
        // Three thousandths of a radian from the side, or an empty triangle: left to the card.
        return seen < 0 && seen * seen > 1e-5F * (nx * nx + ny * ny + nz * nz) * (ex * ex + ey * ey + ez * ez);
    }

    /** Only for the comparison of the pictures with and without it. */
    static void off(boolean value) {
        off = value;
    }
}
