package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.zenkaismputilities.mixin.VertexBufferAccess;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Auras 3D de DragonMineZ : même image, bien moins de calcul. Leur forme répète chaque point pour les quatre faces qui le touchent, et la carte
 * graphique refaisait à chaque fois son calcul, très lourd pour l'aura à pointes. Ici, chaque point n'est gardé qu'une fois ; les triangles, leur
 * ordre et les points sont exactement les mêmes.
 */
public final class AuraMesh {
    private AuraMesh() {}

    /** Pour comparer les images avec et sans, dans les essais. */
    static boolean off;

    /** À la place de l'envoi normal d'une forme. */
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
            // Même découpe des faces en triangles que le jeu.
            for (int i = 0; i + 3 < count; i += 4)
                indices.putInt(order[i]).putInt(order[i + 1]).putInt(order[i + 2]).putInt(order[i + 2]).putInt(order[i + 3]).putInt(order[i]);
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

    /** Points différents, à l'octet près, dans l'ordre de leur première apparition ; order : le numéro de chaque point d'origine. */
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

    /** Aura « 3D Spikes » : huit calculs par point qui ne servent qu'en haut (multipliés par zéro ailleurs). Un autre texte n'est pas touché. */
    public static String lighter(String source) {
        return source == null || off || !source.contains(MIX) ? source : source.replace(MIX, "(crown > 0.0 ? " + MIX + " : 1.0)");
    }
}
