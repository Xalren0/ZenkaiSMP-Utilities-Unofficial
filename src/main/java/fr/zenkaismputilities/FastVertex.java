package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferVertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.lwjgl.system.MemoryUtil;

/**
 * Avec un shader, Oculus agrandit le format des sommets et le jeu perd son écriture directe : chaque joueur est alors
 * écrit élément par élément. On remet une écriture directe, qui pose exactement les mêmes octets.
 * Format « ENTITY » d'Oculus 1.8.0, vérifié par CompatPlugin.
 */
public final class FastVertex {
    /** Ajouté à BufferBuilder quand Oculus est bien celui qui a été vérifié. */
    public interface Ready {}

    public static final int SIZE = 56;
    private static final VertexFormat FORMAT;
    private static final MethodHandle EXTENDING, COUNT, INCREMENT, RESET, ENTITY, BLOCK_ENTITY, ITEM;

    static {
        VertexFormat format = null;
        MethodHandle[] h = new MethodHandle[7];
        try {
            MethodHandles.Lookup look = MethodHandles.publicLookup();
            Class<?> builder = Class.forName("net.irisshaders.iris.vertices.IrisExtendedBufferBuilder");
            Class<?> state = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState");
            Object current = state.getField("INSTANCE").get(null);
            h[0] = on(look, builder, "iris$extending", boolean.class);
            h[1] = on(look, builder, "iris$vertexCount", int.class);
            h[2] = on(look, builder, "iris$incrementVertexCount", void.class);
            h[3] = on(look, builder, "iris$resetVertexCount", void.class);
            String[] ids = {"getCurrentRenderedEntity", "getCurrentRenderedBlockEntity", "getCurrentRenderedItem"};
            for (int i = 0; i < ids.length; i++)
                h[4 + i] = look.findVirtual(state, ids[i], MethodType.methodType(int.class)).bindTo(current);
            VertexFormat found = (VertexFormat) Class.forName("net.irisshaders.iris.vertices.IrisVertexFormats").getField("ENTITY").get(null);
            if (found.getVertexSize() == SIZE) format = found;
        } catch (Throwable ignored) {
            // Oculus absent ou différent : le jeu garde son écriture.
        }
        FORMAT = format;
        EXTENDING = h[0];
        COUNT = h[1];
        INCREMENT = h[2];
        RESET = h[3];
        ENTITY = h[4];
        BLOCK_ENTITY = h[5];
        ITEM = h[6];
    }

    private FastVertex() {}

    private static MethodHandle on(MethodHandles.Lookup look, Class<?> type, String name, Class<?> result) throws ReflectiveOperationException {
        return look.findVirtual(type, name, MethodType.methodType(result)).asType(MethodType.methodType(result, BufferBuilder.class));
    }

    public static boolean handles(BufferBuilder builder, VertexFormat format, VertexFormat.Mode mode) {
        if (!(builder instanceof Ready) || format != FORMAT || format == null || mode != VertexFormat.Mode.QUADS) return false;
        try {
            return (boolean) EXTENDING.invokeExact(builder);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Vrai si une face peut commencer ici. */
    public static boolean between(BufferBuilder builder) {
        try {
            return (int) COUNT.invokeExact(builder) == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Entité et bloc en cours de dessin (octets 36 à 39). */
    static int ids() throws Throwable {
        return (short) (int) ENTITY.invokeExact() & 0xFFFF | (int) BLOCK_ENTITY.invokeExact() << 16;
    }

    /** Objet en cours de dessin (octets 40 et 41). */
    static short item() throws Throwable {
        return (short) (int) ITEM.invokeExact();
    }

    /** Un sommet complet à l'adresse p. Les octets de remplissage (35, 54 et 55) restent intacts, comme avant. */
    public static void write(BufferBuilder builder, long p, float x, float y, float z, float r, float g, float b, float a,
                             float u, float v, int overlay, int light, float nx, float ny, float nz) {
        MemoryUtil.memPutFloat(p, x);
        MemoryUtil.memPutFloat(p + 4, y);
        MemoryUtil.memPutFloat(p + 8, z);
        MemoryUtil.memPutInt(p + 12, (int) (r * 255) & 255 | ((int) (g * 255) & 255) << 8 | ((int) (b * 255) & 255) << 16 | (int) (a * 255) << 24);
        MemoryUtil.memPutFloat(p + 16, u);
        MemoryUtil.memPutFloat(p + 20, v);
        MemoryUtil.memPutInt(p + 24, overlay);
        MemoryUtil.memPutInt(p + 28, light);
        MemoryUtil.memPutByte(p + 32, BufferVertexConsumer.normalIntValue(nx));
        MemoryUtil.memPutByte(p + 33, BufferVertexConsumer.normalIntValue(ny));
        MemoryUtil.memPutByte(p + 34, BufferVertexConsumer.normalIntValue(nz));
        int count;
        try {
            MemoryUtil.memPutShort(p + 36, (short) (int) ENTITY.invokeExact());
            MemoryUtil.memPutShort(p + 38, (short) (int) BLOCK_ENTITY.invokeExact());
            MemoryUtil.memPutShort(p + 40, (short) (int) ITEM.invokeExact());
            INCREMENT.invokeExact(builder);
            count = (int) COUNT.invokeExact(builder);
            if (count == 4) RESET.invokeExact(builder);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
        MemoryUtil.memPutLong(p + 42, 0);
        MemoryUtil.memPutInt(p + 50, 0);
        if (count == 4) finish(p - 3 * SIZE);
    }

    /** Fin d'une face : milieu de texture, normale et tangente. Mêmes calculs, dans le même ordre, qu'Oculus. */
    static void finish(long p) {
        long p1 = p + SIZE, p2 = p1 + SIZE, p3 = p2 + SIZE;
        float x0 = MemoryUtil.memGetFloat(p), y0 = MemoryUtil.memGetFloat(p + 4), z0 = MemoryUtil.memGetFloat(p + 8);
        float x1 = MemoryUtil.memGetFloat(p1), y1 = MemoryUtil.memGetFloat(p1 + 4), z1 = MemoryUtil.memGetFloat(p1 + 8);
        float x2 = MemoryUtil.memGetFloat(p2), y2 = MemoryUtil.memGetFloat(p2 + 4), z2 = MemoryUtil.memGetFloat(p2 + 8);
        float x3 = MemoryUtil.memGetFloat(p3), y3 = MemoryUtil.memGetFloat(p3 + 4), z3 = MemoryUtil.memGetFloat(p3 + 8);
        float u0 = MemoryUtil.memGetFloat(p + 16), v0 = MemoryUtil.memGetFloat(p + 20);
        float u1 = MemoryUtil.memGetFloat(p1 + 16), v1 = MemoryUtil.memGetFloat(p1 + 20);
        float u2 = MemoryUtil.memGetFloat(p2 + 16), v2 = MemoryUtil.memGetFloat(p2 + 20);
        float midU = 0f + u0, midV = 0f + v0;
        midU = (midU + u1 + u2 + MemoryUtil.memGetFloat(p3 + 16)) / 4f;
        midV = (midV + v1 + v2 + MemoryUtil.memGetFloat(p3 + 20)) / 4f;

        float dx0 = x2 - x0, dy0 = y2 - y0, dz0 = z2 - z0;
        float dx1 = x3 - x1, dy1 = y3 - y1, dz1 = z3 - z1;
        float nx = dy0 * dz1 - dz0 * dy1, ny = dz0 * dx1 - dx0 * dz1, nz = dx0 * dy1 - dy0 * dx1;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length != 0) {
            nx /= length;
            ny /= length;
            nz /= length;
        }
        int normal = pack(nx, ny, nz, 0);
        int tangent = tangent(nx, ny, nz, x1 - x0, y1 - y0, z1 - z0, dx0, dy0, dz0, u1 - u0, v1 - v0, u2 - u0, v2 - v0);
        for (long at = p; at <= p3; at += SIZE) {
            MemoryUtil.memPutInt(at + 32, normal);
            MemoryUtil.memPutFloat(at + 42, midU);
            MemoryUtil.memPutFloat(at + 46, midV);
            MemoryUtil.memPutInt(at + 50, tangent);
        }
    }

    static int tangent(float nx, float ny, float nz, float ax, float ay, float az, float bx, float by, float bz,
                               float du1, float dv1, float du2, float dv2) {
        float d = du1 * dv2 - du2 * dv1;
        float f = d == 0 ? 1f : 1f / d;
        float tx = f * (dv2 * ax - dv1 * bx), ty = f * (dv2 * ay - dv1 * by), tz = f * (dv2 * az - dv1 * bz);
        float t = inverse(tx * tx + ty * ty + tz * tz);
        tx *= t;
        ty *= t;
        tz *= t;
        float cx = f * (-du2 * ax + du1 * bx), cy = f * (-du2 * ay + du1 * by), cz = f * (-du2 * az + du1 * bz);
        float c = inverse(cx * cx + cy * cy + cz * cz);
        cx *= c;
        cy *= c;
        cz *= c;
        float dot = cx * (ty * nz - tz * ny) + cy * (tz * nx - tx * nz) + cz * (tx * ny - ty * nx);
        return pack(tx, ty, tz, dot < 0 ? -1f : 1f);
    }

    private static float inverse(float value) {
        return value == 0 ? 1f : (float) (1 / Math.sqrt(value));
    }

    private static int pack(float x, float y, float z, float w) {
        return (int) (x * 127) & 255 | ((int) (y * 127) & 255) << 8 | ((int) (z * 127) & 255) << 16 | ((int) (w * 127) & 255) << 24;
    }
}
