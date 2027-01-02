package fr.zenkaismputilities.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.zenkaismputilities.mixin.VertexBufferAccess;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

/**
 * 3D auras of DragonMineZ: same picture, far less computation. Their shape repeats each point for the four faces that touch it, and the
 * graphics card redid its computation every time, very heavy for the spiked aura. Here, each point is kept only once; the triangles,
 * their order and the points are exactly the same.
 */
public final class AuraMesh {
    private AuraMesh() {}

    /** To compare pictures with and without it, in the trials. */
    private static boolean off;

    /** In place of the normal upload of a shape. */
    public static void upload(VertexBuffer mesh, BufferBuilder.RenderedBuffer built) {
        BufferBuilder.DrawState state = built.drawState();
        if (off || state.mode() != VertexFormat.Mode.QUADS || state.vertexCount() < 64 || !state.sequentialIndex()) {
            mesh.upload(built);
            return;
        }
        int step = state.format().getVertexSize(), count = state.vertexCount();
        byte[] all = new byte[count * step];
        built.vertexBuffer().get(all);
        mesh.upload(built);

        int[] order = new int[count];
        byte[] points = new byte[all.length];
        int kept = unique(all, step, order, points);
        ByteBuffer data = MemoryUtil.memAlloc(kept * step), indices = MemoryUtil.memAlloc(count / 4 * 6 * 4);
        try {
            data.put(points, 0, kept * step).flip();
            // Same splitting of faces into triangles as the game.
            for (int i = 0; i + 3 < count; i += 4)
                indices.putInt(order[i]).putInt(order[i + 1]).putInt(order[i + 2]).putInt(order[i + 2]).putInt(order[i
                + 3]).putInt(order[i]);
            indices.flip();
            VertexBufferAccess inside = (VertexBufferAccess) mesh;
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, inside.zenkaismp$points());
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
            GlStateManager._glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, inside.zenkaismp$order());
            GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indices, GL15.GL_STATIC_DRAW);
            inside.zenkaismp$shared(null);
            inside.zenkaismp$type(VertexFormat.IndexType.INT);
        } finally {
            MemoryUtil.memFree(data);
            MemoryUtil.memFree(indices);
        }
    }

    /** Different points, to the byte, in the order of their first appearance; order: the number of each original point. */
    static int unique(byte[] all, int step, int[] order, byte[] points) {
        Map<ByteBuffer, Integer> known = new HashMap<>();
        for (int i = 0; i < order.length; i++) {
            int kept = known.size();
            Integer same = known.putIfAbsent(ByteBuffer.wrap(all, i * step, step), kept);
            if (same == null) System.arraycopy(all, i * step, points, kept * step, step);
            order[i] = same == null ? kept : same;
        }
        return known.size();
    }

    private static final String CROWN = "crownPulse(bigColumns, 11.0 + fringeSeed, spikeTime)", MIX = "mix(CROWN_FLOOR, 1.0, " + CROWN + ")";

    /**
     * "3D Spikes" aura: eight computations per point that are only useful at the top (multiplied by zero elsewhere). Another text is left
     * untouched.
     */
    public static String lighter(String source) {
        return source == null || off || !source.contains(MIX) ? source : source.replace(MIX, "(crown > 0.0 ? " + MIX + " : 1.0)");
    }

    static boolean off() {
        return off;
    }

    /** Only for the comparison of the pictures with and without it. */
    static void off(boolean value) {
        off = value;
    }
}
