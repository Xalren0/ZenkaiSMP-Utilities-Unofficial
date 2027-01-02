package fr.zenkaismputilities.emote;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.wardrobe.LimbLogic;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Faces drawn on a limb: cut at the joint and bent, then given to the real buffer. Skin, sleeve or armour, whoever draws them. */
final class BentVertices implements VertexConsumer {
    private final VertexConsumer to;
    private final BendLogic joint;
    /** From the space of the model to the one of the buffer, and back. */
    private final Matrix4f out, in;
    private final Matrix4f turn;
    private final float[] face = new float[4 * LimbLogic.SIZE], heights = new float[4];
    private final Vector3f point = new Vector3f(), normal = new Vector3f();
    private int vertex, color = -1, overlay, light;
    private boolean fixed;

    BentVertices(VertexConsumer to, BendLogic joint, Matrix4f pose) {
        this.to = to;
        this.joint = joint;
        out = new Matrix4f(pose);
        in = new Matrix4f(pose).invert();
        turn = new Matrix4f(pose).rotate(joint.angle(), joint.axisX(), 0, joint.axisZ()).mul(in);
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        in.transformPosition(point.set((float) x, (float) y, (float) z));
        int at = vertex * LimbLogic.SIZE;
        face[at] = point.x;
        face[at + 1] = point.y;
        face[at + 2] = point.z;
        return this;
    }

    @Override
    public VertexConsumer color(int r, int g, int b, int a) {
        if (!fixed) color = a << 24 | r << 16 | g << 8 | b;
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        face[vertex * LimbLogic.SIZE + 3] = u;
        face[vertex * LimbLogic.SIZE + 4] = v;
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        overlay = u & 0xFFFF | v << 16;
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        light = u & 0xFFFF | v << 16;
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        normal.set(x, y, z);
        return this;
    }

    @Override
    public void defaultColor(int r, int g, int b, int a) {
        fixed = false;
        color(r, g, b, a);
        fixed = true;
    }

    @Override
    public void unsetDefaultColor() {
        fixed = false;
    }

    @Override
    public void endVertex() {
        if (++vertex < 4) return;
        vertex = 0;
        boolean flat = true;
        for (int i = 0; i < 4; i++) {
            heights[i] = joint.above(face[i * LimbLogic.SIZE + 1]);
            flat &= heights[i] == 0;
        }
        if (flat) {
            // Lid lying on the joint, like the top of a glove.
            write(face.clone(), true);
            return;
        }
        write(LimbLogic.clip(face, 0, heights), false);
        for (int i = 0; i < 4; i++) heights[i] = -heights[i];
        write(LimbLogic.clip(face, 0, heights), true);
    }

    private void write(float[] points, boolean lower) {
        if (points.length == 0) return;
        float nx = normal.x, ny = normal.y, nz = normal.z;
        if (lower) {
            turn.transformDirection(point.set(nx, ny, nz)).normalize();
            nx = point.x;
            ny = point.y;
            nz = point.z;
        }
        // Half a step more: the buffer cuts the decimals.
        float r = ((color >> 16 & 255) + 0.5f) / 255, g = ((color >> 8 & 255) + 0.5f) / 255, b = ((color & 255) + 0.5f) / 255,
                a = ((color >>> 24) + 0.5f) / 255;
        for (int k = 0; k < points.length; k += LimbLogic.SIZE) {
            joint.bend(points, k, lower);
            out.transformPosition(point.set(points[k], points[k + 1], points[k + 2]));
            to.vertex(point.x, point.y, point.z, r, g, b, a, points[k + 3], points[k + 4], overlay, light, nx, ny, nz);
        }
    }
}
