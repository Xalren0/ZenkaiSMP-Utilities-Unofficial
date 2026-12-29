package fr.zenkaismputilities;

import net.minecraftforge.fml.ModList;

/**
 * Distant Horizons 3.5.0 avec Oculus. Il croit toujours qu'un shader est actif, et son nouveau dessin ne sait plus lire le
 * format prévu pour les shaders : sans shader, plus de terrain lointain. Avec un shader, les plus grands morceaux ne
 * peuvent plus être dessinés mais les plus petits les attendent : au-delà de 1024 chunks, plus rien ne s'affiche non plus.
 */
public final class DhLimit {
    /** Un morceau de terrain de Distant Horizons (voir compat/DhSectionMixin). */
    public interface Section {
        boolean zenkaismp$ready();

        long zenkaismp$pos();
    }

    /** Un morceau de niveau n contient des colonnes de niveau n - 6. */
    private static final int SECTION = 6;
    private static final int NONE = 127;
    private static final String CORE = "com.seibel.distanthorizons.";

    private static int largest = -1;

    private DhLimit() {}

    /** Vrai si Distant Horizons a ces deux défauts : à partir de la 3.5.0, et seulement avec Oculus. */
    public static boolean active() {
        if (largest < 0) largest = find();
        return largest < NONE;
    }

    /** Un shader est-il vraiment en marche ? */
    public static boolean shaders() {
        return ShaderView.pack();
    }

    /** Vrai si Distant Horizons ne saura jamais dessiner ce morceau. */
    public static boolean never(Object section) {
        // Le niveau est dans les sept premiers bits de la position.
        return active() && section instanceof Section s && (s.zenkaismp$pos() & 127) > largest && shaders();
    }

    private static int find() {
        if (!ModList.get().isLoaded("oculus")) return NONE;
        try {
            Class<?> format = Class.forName(CORE + "api.enums.rendering.EDhApiTerrainVertexFormat");
            Object old = format.getField("POS_META_COLOR_MATERIAL_NORMAL_TEXTURE").get(null);
            Object level = Class.forName(CORE + "core.dataObjects.render.bufferBuilding.LodQuadBuilder")
                    .getMethod("getLowestRenderableDetailLevel", format).invoke(null, old);
            return Math.min(NONE, ((Number) level).intValue() + SECTION);
        } catch (ReflectiveOperationException | LinkageError e) {
            // Avant la 3.5.0, pas de limite.
            return NONE;
        }
    }
}
