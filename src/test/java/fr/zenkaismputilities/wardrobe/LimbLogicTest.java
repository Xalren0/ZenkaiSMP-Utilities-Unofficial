package fr.zenkaismputilities.wardrobe;

import java.util.HashSet;
import java.util.Set;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class LimbLogicTest {
    private static int[] levels(int value) {
        int[] all = new int[LimbLogic.COUNT];
        Arrays.setAll(all, i -> LimbLogic.level(value, i));
        return all;
    }

    @Test
    public void everyChoiceHasItsOwnValue() {
        Set<Integer> values = new HashSet<>();
        for (int n = 0; n < LimbLogic.VALUES; n++) {
            int value = 0;
            for (int limb = 0; limb < LimbLogic.COUNT; limb++) value = LimbLogic.with(value, limb, LimbLogic.level(n, limb));
            assertEquals(n, value);
            assertTrue(LimbLogic.valid(value) && values.add(value));
            assertArrayEquals(levels(n), levels(value));
        }
        assertFalse(LimbLogic.valid(-1));
        assertFalse(LimbLogic.valid(LimbLogic.VALUES));
    }

    @Test
    public void changingOneLimbLeavesTheOthers() {
        int value = LimbLogic.with(0, LimbLogic.LEFT_ARM, LimbLogic.WHOLE);
        value = LimbLogic.with(value, LimbLogic.RIGHT_LEG, LimbLogic.HALF);
        assertArrayEquals(new int[]{0, 2, 1, 0}, levels(value));
        value = LimbLogic.with(value, LimbLogic.LEFT_ARM, LimbLogic.SHOWN);
        assertArrayEquals(new int[]{0, 0, 1, 0}, levels(value));
    }

    @Test
    public void onlyLimbBonesAreHidden() {
        assertEquals(LimbLogic.RIGHT_ARM, LimbLogic.limb("right_arm"));
        assertEquals(LimbLogic.LEFT_LEG, LimbLogic.limb("left_leg"));
        for (String bone : new String[]{"body", "head", "tail1", "armorRightArm", ""}) assertEquals(-1, LimbLogic.limb(bone));
    }

    /** 1 by 1 square, the image follows the height: cut in the middle, it keeps its top half and the right half of the image. */
    @Test
    public void faceIsCutWithItsPicture() {
        float[] face = {0, 0, 0, 0, 1, 1, 0, 0, 1, 1, 1, 1, 0, 1, 0, 0, 1, 0, 0, 0};
        float[] kept = LimbLogic.clip(face, 0, new float[]{-.5f, -.5f, .5f, .5f});
        assertEquals(4 * LimbLogic.SIZE, kept.length);
        float low = 9, high = -9;
        for (int i = 0; i < kept.length; i += LimbLogic.SIZE) {
            low = Math.min(low, kept[i + 1]);
            high = Math.max(high, kept[i + 1]);
            assertEquals(1 - kept[i + 1], kept[i + 4], 1e-6f);
            assertEquals(kept[i], kept[i + 3], 1e-6f);
        }
        assertEquals(.5f, low, 1e-6f);
        assertEquals(1, high, 1e-6f);
        assertArrayEquals(face, LimbLogic.clip(face, 0, new float[]{0, 0, 1, 1}), 0);
        assertEquals(0, LimbLogic.clip(face, 0, new float[]{-1, -1, 0, 0}).length);
        assertEquals(0, LimbLogic.clip(face, 0, new float[]{-1, -1, -1, -1}).length);
    }

    /** Slanted cut: one kept corner makes one face, one lost corner makes two. Nothing is left under the cut. */
    @Test
    public void slantedCutKeepsWholeFaces() {
        float[] face = {0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 1, 0, 0, 0};
        float[] one = LimbLogic.clip(face, 0, new float[]{1, -1, -3, -1}), three = LimbLogic.clip(face, 0, new float[]{-1, 1, 3, 1});
        assertEquals(4 * LimbLogic.SIZE, one.length);
        assertEquals(8 * LimbLogic.SIZE, three.length);
        for (int i = 0; i < one.length; i += LimbLogic.SIZE) assertTrue(one[i] + one[i + 1] <= .5f + 1e-6f);
        for (int i = 0; i < three.length; i += LimbLogic.SIZE) assertTrue(three[i] + three[i + 1] >= .5f - 1e-6f);
    }

    @Test
    public void boxStopsAtTheCut() {
        assertNull(LimbLogic.shorten(-2, 12, 0, -2));
        assertArrayEquals(new float[]{-2, 12, 0}, LimbLogic.shorten(-2, 12, 0, 10), 0);
        assertArrayEquals(new float[]{-2, 6, 0}, LimbLogic.shorten(-2, 12, 0, 4), 1e-6f);
        // Inflated box, like an armour: the top does not move, and the bottom falls on the cut.
        float[] box = LimbLogic.shorten(-2, 12, 1, 4);
        assertEquals(-3, box[0] - box[2], 1e-6f);
        assertEquals(4, box[0] + box[1] + box[2], 1e-6f);
        assertEquals(12 / 14f, box[1] / (box[1] + 2 * box[2]), 1e-6f);
    }

    @Test
    public void middleOfTheLimb() {
        assertEquals(6, LimbLogic.middle(new float[]{12, 0, 3}), 0);
    }
}
