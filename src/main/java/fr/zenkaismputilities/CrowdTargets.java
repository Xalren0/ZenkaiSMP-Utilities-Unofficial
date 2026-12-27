package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Trouve les vrais tampons derrière un VertexConsumer. Un joueur transformé est dessiné dans deux tampons à la fois :
 * le sien, et le masque de DragonMineZ, qui garde les places mais impose la couleur, la lumière et la normale.
 */
public final class CrowdTargets {
    /** Ajouté à VertexMultiConsumer.Double. */
    public interface Twin {
        VertexConsumer zenkaismp$first();

        VertexConsumer zenkaismp$second();
    }

    /** Ajouté au masque de DragonMineZ. */
    public interface Mask {
        VertexConsumer zenkaismp$target();

        int zenkaismp$color();
    }

    static final int MAX = 4;
    static final CrowdBuffer[] BUFFERS = new CrowdBuffer[MAX];
    static final boolean[] MASKED = new boolean[MAX];
    static final int[] COLORS = new int[MAX];
    private static VertexConsumer known;
    private static boolean plain;
    private static int count;

    private CrowdTargets() {}

    /** Nombre de tampons à remplir, ou 0 si l'un d'eux n'est pas connu. */
    static int find(VertexConsumer consumer) {
        count = 0;
        return into(consumer) ? count : 0;
    }

    private static boolean into(VertexConsumer consumer) {
        if (consumer instanceof Twin twin) return into(twin.zenkaismp$first()) && into(twin.zenkaismp$second());
        boolean masked = consumer instanceof Mask;
        VertexConsumer target = consumer instanceof Mask mask ? mask.zenkaismp$target() : consumer;
        if (count == MAX || !(target instanceof CrowdBuffer buffer)) return false;
        // Deux fois le même tampon : les faces y seraient entrelacées, on laisse le jeu faire.
        for (int i = 0; i < count; i++) if (BUFFERS[i] == buffer) return false;
        BUFFERS[count] = buffer;
        MASKED[count] = masked;
        COLORS[count++] = masked ? ((Mask) consumer).zenkaismp$color() : 0;
        return true;
    }

    /** Vrai si un sommet envoyé d'un coup donne ici la même chose que les sept appels séparés. */
    public static boolean whole(VertexConsumer consumer) {
        if (consumer instanceof BufferBuilder) return true;
        if (consumer != known) {
            known = consumer;
            plain = simple(consumer);
        }
        return plain;
    }

    private static boolean simple(VertexConsumer consumer) {
        if (consumer instanceof Twin twin) return simple(twin.zenkaismp$first()) && simple(twin.zenkaismp$second());
        return consumer instanceof BufferBuilder || consumer instanceof Mask;
    }
}
