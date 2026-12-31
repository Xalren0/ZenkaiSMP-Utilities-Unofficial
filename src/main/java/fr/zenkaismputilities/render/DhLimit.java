package fr.zenkaismputilities.render;

import net.minecraftforge.fml.ModList;

/**
 * Distant Horizons 3.5.0 with Oculus. It always believes a shader is active, and its new drawing can no longer read the format meant for
 * shaders: without a shader, no more distant terrain. With a shader, the largest sections can no longer be drawn but the smaller ones
 * wait for them: beyond 1024 chunks, nothing is displayed either.
 */
public final class DhLimit {
    /** A terrain section of Distant Horizons (see compat DhSectionMixin). */
    public interface Section {
        boolean zenkaismp$ready();

        long zenkaismp$pos();
    }

    /** A section of level n holds columns of level n - 6. */
    private static final int SECTION = 6;
    private static final int NONE = 127;
    private static final String CORE = "com.seibel.distanthorizons.";

    private static int largest = -1;

    private DhLimit() {}

    /** True when Distant Horizons has these two defects: from 3.5.0 on, and only with Oculus. */
    public static boolean active() {
        if (largest < 0) largest = find();
        return largest < NONE;
    }

    /** Is a shader really running? */
    public static boolean shaders() {
        return ShaderView.pack();
    }

    /** True when Distant Horizons will never be able to draw this section. */
    public static boolean never(Object section) {
        // The level is in the first seven bits of the position.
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
            // Before 3.5.0, no limit.
            return NONE;
        }
    }
}
