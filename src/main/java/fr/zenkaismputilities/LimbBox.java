package fr.zenkaismputilities;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

import java.util.Set;

/** Arguments d'une boîte de modèle du jeu. */
public record LimbBox(int u, int v, float x, float y, float z, float dx, float dy, float dz, float gx, float gy, float gz, boolean mirror, float wide, float high, Set<Direction> faces) {
    /** La même boîte arrêtée à cette hauteur (y descend), null s'il n'en reste rien. */
    public ModelPart.Cube shorter(ModelPart.Cube whole, float cut) {
        float[] left = LimbLogic.shorten(y, dy, gy, cut);
        if (left == null) return null;
        if (left[1] == dy) return whole;
        return new ModelPart.Cube(u, v, x, left[0], z, dx, left[1], dz, gx, left[2], gz, mirror, wide, high, faces);
    }
}
