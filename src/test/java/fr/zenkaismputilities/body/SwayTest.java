package fr.zenkaismputilities.body;

import static org.junit.Assert.*;

import org.junit.Test;

public class SwayTest {
    /** Head looking towards -z of the world, lowered by these degrees. */
    private static double[] head(double down) {
        double c = Math.cos(Math.toRadians(down)), s = Math.sin(Math.toRadians(down));
        return new double[]{1, 0, 0, 0, c, -s, 0, s, c};
    }

    private static void still(Sway sway, double[] axes) {
        for (int i = 0; i < 300; i++) sway.step(0, 0, 0, axes, 1 / 60.0);
    }

    @Test
    public void hangsStraightDown() {
        Sway sway = new Sway();
        still(sway, head(0));
        assertArrayEquals(new float[3], sway.lean, 1e-3f);
        still(sway, head(50));
        assertTrue("away from the chest", sway.lean[2] < -0.5 && sway.lean[1] > 0.1);
        still(sway, head(-50));
        assertEquals("not inside the neck", 0, sway.lean[2], 1e-3);
    }

    @Test
    public void swingsThenRests() {
        Sway sway = new Sway();
        still(sway, head(0));
        double x = 0;
        for (int i = 0; i < 60; i++) sway.step(x += 5.6 / 60, 0, 0, head(0), 1 / 60.0);
        assertTrue("behind the run " + sway.lean[0], sway.lean[0] < -0.15 && sway.lean[0] > -0.7);
        float most = -1;
        for (int i = 0; i < 60; i++) {
            sway.step(x, 0, 0, head(0), 1 / 60.0);
            most = Math.max(most, sway.lean[0]);
        }
        assertTrue("goes past its place " + most, most > 0.1);
        for (int i = 0; i < 200; i++) sway.step(x, 0, 0, head(0), 1 / 60.0);
        assertEquals(0, sway.lean[0], 1e-3);
        sway.step(x + 500, 0, 0, head(0), 1 / 60.0);
        assertEquals("teleported", 0, sway.lean[0], 1e-3);
    }

    @Test
    public void staysBoundedAtAnySpeed() {
        java.util.Random random = new java.util.Random(4);
        Sway sway = new Sway();
        float[] groups = new float[Sway.GROUPS * 3];
        double[] at = new double[3];
        for (int i = 0; i < 20000; i++) {
            for (int k = 0; k < 3; k++) at[k] += random.nextGaussian() * 2;
            sway.step(at[0], at[1], at[2], head(random.nextInt(180) - 90), random.nextDouble() * 0.4);
            for (float lean : sway.lean) assertTrue(Math.abs(lean) <= 0.86f);
            assertTrue(sway.lean[2] <= 0);
            Sway.groups(sway.lean, i * 0.05, i % 2 == 0, 1, groups);
            for (int g = 0; g < Sway.GROUPS; g++) {
                assertTrue(groups[g * 3 + 2] <= 0);
                if (g / Sway.PHASES == 1) assertTrue(groups[g * 3] >= 0);
                if (g / Sway.PHASES == 2) assertTrue(groups[g * 3] <= 0);
            }
        }
    }
}
