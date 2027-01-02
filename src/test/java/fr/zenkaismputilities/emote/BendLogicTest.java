package fr.zenkaismputilities.emote;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BendLogicTest {
    private static float[] bent(BendLogic joint, boolean lower, float x, float y, float z) {
        float[] point = {x, y, z};
        joint.bend(point, 0, lower);
        return point;
    }

    @Test
    public void bothHalvesMeet() {
        for (float[] way : new float[][]{{90, 0}, {-60, 0}, {40, 70}, {0, -110}, {200, 0}}) {
            BendLogic joint = new BendLogic(6, 18, 0, way[0], way[1]);
            for (float x = 4; x <= 8; x += 4) for (float z = -2; z <= 2; z += 4)
                assertArrayEquals(bent(joint, false, x, 18, z), bent(joint, true, x, 18, z), 1e-4f);
        }
    }

    @Test
    public void handGoesForward() {
        BendLogic elbow = new BendLogic(6, 18, 0, 90, 0);
        assertArrayEquals(new float[]{6, 18, -6}, bent(elbow, true, 6, 12, 0), 1e-4f);
        // Sideways: towards the growing x of the model.
        assertArrayEquals(new float[]{12, 18, 0}, bent(new BendLogic(6, 18, 0, 0, 90), true, 6, 12, 0), 1e-4f);
        assertArrayEquals(new float[]{2, 6, 6}, bent(new BendLogic(2, 6, 0, -90, 0), true, 2, 0, 0), 1e-4f);
    }

    @Test
    public void shoulderStays() {
        BendLogic elbow = new BendLogic(6, 18, 0, 100, 0);
        assertArrayEquals(new float[]{8, 24, -2}, bent(elbow, false, 8, 24, -2), 0);
        assertEquals(0, elbow.above(18.00001f), 0);
    }

    /** What is held turns like the hand. */
    @Test
    public void axisAgrees() {
        BendLogic elbow = new BendLogic(0, 0, 0, 50, 30);
        org.joml.Vector3f hand = new org.joml.Vector3f(0, -6, 0)
                .rotateAxis(elbow.angle(), elbow.axisX(), 0, elbow.axisZ());
        assertArrayEquals(bent(elbow, true, 0, -6, 0), new float[]{hand.x, hand.y, hand.z}, 1e-4f);
    }
}
