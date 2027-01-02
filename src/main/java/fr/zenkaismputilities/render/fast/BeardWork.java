package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Faces of a beard, written by another core. Eleven numbers for each corner: place, image, normal, shade, movement and its group. */
public final class BeardWork extends LateWork {
    public static final int CORNER = 11;
    private static final ArrayDeque<BeardWork> SPARE = new ArrayDeque<>();
    private static boolean broken;

    private final Matrix4f pose = new Matrix4f();
    private final Matrix3f normal = new Matrix3f();
    private float[] shape;
    private final float[] sway = new float[36];
    private boolean moving;
    private float red, green, blue;
    private int light, overlay;

    private BeardWork() {}

    /** shape must no longer change. sway: movement of each group of locks, or null. */
    public static void draw(VertexConsumer to, float[] shape, Matrix4f pose, Matrix3f normal, float[] color, float[] sway, int light, int overlay) {
        BeardWork work = SPARE.isEmpty() ? new BeardWork() : SPARE.pop();
        work.shape = shape;
        work.moving = sway != null;
        if (sway != null) System.arraycopy(sway, 0, work.sway, 0, sway.length);
        work.pose.set(pose);
        work.normal.set(normal);
        work.red = color[0];
        work.green = color[1];
        work.blue = color[2];
        work.light = light;
        work.overlay = overlay;
        try {
            if (!broken && on() && targets(to)) {
                work.submit();
                return;
            }
            settle(to);
        } catch (Throwable e) {
            broken = true;
            FastLog.LOG.warn("Fast rendering: beards left to one core", e);
        }
        work.write(to);
        work.done();
    }

    private void write(VertexConsumer to) {
        Matrix4f m = pose;
        Matrix3f n = normal;
        float[] s = shape;
        for (int i = 0; i < s.length; i += CORNER) {
            float x = s[i], y = s[i + 1], z = s[i + 2], nx = s[i + 5], ny = s[i + 6], nz = s[i + 7], shade = s[i + 8], free = s[i + 9];
            if (moving && free > 0) {
                int group = (int) s[i + 10] * 3;
                x += sway[group] * free;
                y += sway[group + 1] * free;
                z += sway[group + 2] * free;
            }
            to.vertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                    m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), red * shade, green * shade, blue * shade, 1, s[i + 3], s[i + 4], overlay,
                    light, n.m00() * nx + n.m10() * ny + n.m20() * nz, n.m01() * nx + n.m11() * ny + n.m21() * nz,
                    n.m02() * nx + n.m12() * ny + n.m22() * nz);
        }
    }

    @Override
    protected void compute() {
        write(sink);
    }

    @Override protected void computed() {}

    @Override
    protected void done() {
        shape = null;
        SPARE.push(this);
    }
}
