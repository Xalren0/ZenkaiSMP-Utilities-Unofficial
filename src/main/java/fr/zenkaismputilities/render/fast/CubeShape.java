package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.vertex.BufferVertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Fixed copy of the cubes of a GeckoLib bone: its rotations are computed once instead of on every frame. The matrix operations remain
 * those of the game, in the same order.
 */
public final class CubeShape {
    /** A cube: pivot, return from the pivot, then rotations (null when the angle is zero). */
    public record Cube(Object source, float px, float py, float pz, float ax, float ay, float az, Quaternionf z, Quaternionf y,
            Quaternionf x,
                       boolean flatX, boolean flatY, boolean flatZ, float[] normals, float[] points) {}

    /** Matrices reused by each thread. */
    static final class Scratch {
        final Matrix4f pose = new Matrix4f();
        final Matrix3f normal = new Matrix3f();
        final Vector4f point = new Vector4f();
        final Vector3f face = new Vector3f();
    }

    /** Normal imposed by the DragonMineZ mask: (0, 1, 0). */
    private static final int UP = 127 << 8;

    public final Cube[] cubes;
    public final int quads;

    public CubeShape(Cube[] cubes) {
        this.cubes = cubes;
        int count = 0;
        for (Cube cube : cubes) count += cube.normals.length / 3;
        quads = count;
    }

    /** Writes all the faces from address p on. Touches nothing else: may run on any thread. */
    void write(Scratch s, long p, Matrix4f pose, Matrix3f normal, boolean extended, boolean up, int color, int overlay, int light,
            int ids, short item) {
        int size = extended ? FastVertex.SIZE : 36;
        for (Cube cube : cubes) {
            s.pose.set(pose).translate(cube.px, cube.py, cube.pz);
            s.normal.set(normal);
            turn(s, cube.z, extended);
            turn(s, cube.y, extended);
            turn(s, cube.x, extended);
            s.pose.translate(cube.ax, cube.ay, cube.az);
            float[] at = cube.points;
            for (int q = 0, k = 0; q < cube.normals.length; q += 3) {
                int packed = extended ? 0 : up ? UP : face(s, cube, q);
                for (int i = 0; i < 4; i++, k += 5, p += size) {
                    s.pose.transform(s.point.set(at[k], at[k + 1], at[k + 2], 1f));
                    MemoryUtil.memPutFloat(p, s.point.x);
                    MemoryUtil.memPutFloat(p + 4, s.point.y);
                    MemoryUtil.memPutFloat(p + 8, s.point.z);
                    MemoryUtil.memPutInt(p + 12, color);
                    MemoryUtil.memPutFloat(p + 16, at[k + 3]);
                    MemoryUtil.memPutFloat(p + 20, at[k + 4]);
                    MemoryUtil.memPutInt(p + 24, overlay);
                    MemoryUtil.memPutInt(p + 28, light);
                    if (extended) {
                        MemoryUtil.memPutInt(p + 36, ids);
                        MemoryUtil.memPutShort(p + 40, item);
                    } else {
                        MemoryUtil.memPutShort(p + 32, (short) packed);
                        MemoryUtil.memPutByte(p + 34, (byte) (packed >> 16));
                    }
                }
                if (extended) FastVertex.finish(p - 4L * size);
            }
        }
    }

    private static void turn(Scratch s, Quaternionf by, boolean extended) {
        if (by == null) return;
        s.pose.rotate(by);
        // In the extended format, the normal is computed again from the face: no need to follow it.
        if (!extended) s.normal.rotate(by);
    }

    private static int face(Scratch s, Cube cube, int q) {
        Vector3f n = s.normal.transform(s.face.set(cube.normals[q], cube.normals[q + 1], cube.normals[q + 2]));
        if (n.x < 0f && (cube.flatY || cube.flatZ)) n.x *= -1f;
        if (n.y < 0f && (cube.flatX || cube.flatZ)) n.y *= -1f;
        if (n.z < 0f && (cube.flatX || cube.flatY)) n.z *= -1f;
        return BufferVertexConsumer.normalIntValue(n.x) & 255 | (BufferVertexConsumer.normalIntValue(n.y) & 255) << 8
                | (BufferVertexConsumer.normalIntValue(n.z) & 255) << 16;
    }
}
