package fr.zenkaismputilities.wardrobe;

import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class WeaponFitTest {
    /** Boxes full of points (x, y, z), turned around the height. */
    private static WeaponFit fit(double turn, double[]... boxes) {
        double[] points = new double[boxes.length * 3000], weights = new double[boxes.length * 1000];
        Arrays.fill(weights, 1);
        Random random = new Random(5);
        for (int n = 0; n < weights.length; n++) {
            double[] b = boxes[n / 1000];
            double x = b[0] + random.nextDouble() * (b[1] - b[0]), z = b[4] + random.nextDouble() * (b[5] - b[4]);
            points[n * 3] = x * Math.cos(turn) - z * Math.sin(turn);
            points[n * 3 + 1] = b[2] + random.nextDouble() * (b[3] - b[2]);
            points[n * 3 + 2] = x * Math.sin(turn) + z * Math.cos(turn);
        }
        return new WeaponFit(points, weights);
    }

    @Test
    public void swordLiesFlatWhateverItsTurn() {
        for (double turn = 0; turn < 6.2; turn += 0.3) {
            WeaponFit fit = fit(turn, new double[]{-0.1, 0.2, -0.2, 1.2, -0.05, 0.05});
            assertFalse(fit.headUp);
            assertEquals(1.4, fit.length, 0.02);
            assertEquals(0.1, fit.thick, 0.02);
            assertEquals("nothing sticks out of a plain blade", 0, fit.inner + fit.outer, 0.02);
            assertEquals("edge on the side that moves away", Math.cos(turn), fit.across[0], 0.05);
            assertEquals(Math.sin(turn), fit.across[2], 0.05);
            // Right-handed axes: along x across = out.
            assertEquals(fit.across[2], fit.out[0], 1e-9);
            assertEquals(-fit.across[0], fit.out[2], 1e-9);
        }
    }

    @Test
    public void axeKeepsItsHeadUp() {
        double[] shaft = {-0.04, 0.04, -0.4, 1.2, -0.04, 0.04}, head = {-0.6, 0, 0.8, 1.2, -0.04, 0.04};
        WeaponFit fit = fit(0, shaft, head, head);
        assertTrue(fit.headUp);
        assertTrue(fit.across[0] < -0.9);
        assertEquals("the handle in the middle of the back", 0, fit.rest[0], 0.02);
    }
}
