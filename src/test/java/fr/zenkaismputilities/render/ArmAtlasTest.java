package fr.zenkaismputilities.render;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ArmAtlasTest {
    private static final int[] FRONT = {32, 16, 8, 24}, SIDE = {40, 16, 8, 24}, END = {0, 0, 8, 8};

    @Test
    public void eachSideOfTheArmHasItsPlace() {
        for (int thick = 3; thick <= 4; thick++) for (int[] corner : new int[][]{{40, 16}, {32, 48}}) {
            int u = corner[0], v = corner[1];
            assertArrayEquals(END, ArmAtlas.side(u + 4, v));
            assertArrayEquals(SIDE, ArmAtlas.side(u, v + 4));
            assertArrayEquals(FRONT, ArmAtlas.side(u + 4, v + 4));
            assertArrayEquals(SIDE, ArmAtlas.side(u + 4 + thick, v + 4));
            assertArrayEquals(FRONT, ArmAtlas.side(u + 8 + thick, v + 4));
        }
    }

    @Test
    public void sleevesAreNotDrawn() {
        assertNull(ArmAtlas.side(40, 36));
        assertNull(ArmAtlas.side(48, 52));
    }
}
