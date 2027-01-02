package fr.zenkaismputilities.quality;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;

/** Fluid or Pretty. Kept by a reset: it says which settings of the game are the ones of the player. */
public final class QualitySettings extends Section {
    /** Settings of the game before the first choice: always the ones of the player. */
    public static final class Before {
        int chunks, blend;
        double entities;
        boolean entityShadows, shaders;
        String clouds, graphics, particles;
    }

    /** QualityLogic.FLUID or PRETTY, empty as long as the player chose nothing. */
    @Kept
    public String qualityMode = "";
    @Kept
    public Before qualityBefore;

    @Override
    public void sanitize() {
        if (!QualityLogic.FLUID.equals(qualityMode) && !QualityLogic.PRETTY.equals(qualityMode)) qualityMode = "";
        if (qualityBefore != null && (qualityBefore.clouds == null || qualityBefore.graphics == null || qualityBefore.particles == null
                || qualityBefore.chunks < 2 || qualityBefore.chunks > 32 || !(qualityBefore.entities > 0)))
            qualityBefore = null;
        if (qualityBefore == null) qualityMode = "";
    }
}
