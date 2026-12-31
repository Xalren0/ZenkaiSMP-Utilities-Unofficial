package fr.zenkaismputilities.render;

import org.junit.Test;
import static org.junit.Assert.*;

public class AuraMeshTest {
    @Test
    public void samePointsAreKeptOnce() {
        byte[] all = {1, 2, 3, 4, 1, 2, 5, 6, 3, 4}, points = new byte[all.length];
        int[] order = new int[5];
        assertEquals(3, AuraMesh.unique(all, 2, order, points));
        assertArrayEquals(new int[]{0, 1, 0, 2, 1}, order);
        for (int i = 0; i < order.length; i++) for (int k = 0; k < 2; k++) assertEquals(all[i * 2 + k], points[order[i] * 2 + k]);
    }

    @Test
    public void onlyTheKnownShaderIsChanged() {
        assertNull(AuraMesh.lighter(null));
        assertEquals("void main() {}", AuraMesh.lighter("void main() {}"));
    }
}
