package fr.zenkaismputilities.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StatLogicTest {
    @Test
    public void onlyWhatCanBePaid() {
        assertTrue(StatLogic.possible(1, 0, 21_000f, 21_000));
        assertFalse("too few TP for one point", StatLogic.possible(1, 0, 20_999f, 21_000));
        assertTrue("points already earned cost nothing", StatLogic.possible(1, 3, 0f, 21_000));
        assertFalse("stat at its cap", StatLogic.possible(0, 3, 1e9f, 10));
        assertFalse(StatLogic.possible(1, 0, 0f, 0));
    }

    @Test
    public void theCostOfAStepFitsInAnInt() throws Exception {
        assertEquals(100_000, StatLogic.step(69_600f, 0, false, level -> 21_000));
        assertEquals(100_000, StatLogic.step(5e9f, 0, false, level -> 21_000));
        assertEquals(100_000, StatLogic.step(5e9f, 0, false, level -> 10));
        assertEquals(1, StatLogic.step(5e9f, 0, false, level -> Integer.MAX_VALUE));
        assertEquals("TP at the limit of the server, 10T", 10_000, StatLogic.step(1e13f, 0, true, level -> 75_016));
        assertEquals("523.4K per point", 1_000, StatLogic.step(1e12, 0, true, level -> 523_400));
    }

    /** At 10T of TP, a lot spends almost all an int can count, and never more: the server would give points for nothing. */
    @Test
    public void aLotSpendsAsMuchAsTheServerCanCount() throws Exception {
        for (int from : new int[]{10, 21_000, 75_016, 523_400, 9_000_000}) for (int slope : new int[]{0, 3, 250}) {
            StatLogic.Cost cost = level -> from + slope * level;
            int step = StatLogic.step(1e13, 1_000, false, cost);
            long total = 0;
            for (int i = 0; i < step; i++) total += cost.at(1_000 + i);
            assertTrue(from + " + " + slope, step >= 1 && total < Integer.MAX_VALUE);
            assertTrue("no slower than the menu", step >= StatLogic.step(1e13, 1_000, true, cost));
            if (slope == 0) assertTrue(step == StatLogic.MOST || total > Integer.MAX_VALUE * 0.99);
        }
    }

    @Test
    public void theMultiplierOfTheMenuFollows() {
        assertEquals(1, StatLogic.shown(1));
        assertEquals(1_000, StatLogic.shown(4_103));
        assertEquals(100_000, StatLogic.shown(100_000));
    }

    @Test
    public void progressUpToTheFirstEnd() {
        assertEquals(0.5, StatLogic.progress(1e13, 5e12, 1000, 900), 1e-9);
        assertEquals(0.9, StatLogic.progress(1e13, 9e12, 1000, 100), 1e-9);
        assertEquals(0, StatLogic.progress(0, 0, 0, 0), 0);
        assertEquals(30, StatLogic.left(0.25, 10_000));
        assertEquals(-1, StatLogic.left(0.001, 10_000));
    }

    @Test
    public void someLotsAhead() {
        assertTrue(StatLogic.ahead(1, 1_000, 50_000, 1e10, 523_400, 0));
        assertFalse("too many", StatLogic.ahead(StatLogic.AHEAD, 1_000, 50_000, 1e10, 523_400, 0));
        assertFalse("stat full", StatLogic.ahead(1, 50_000, 50_000, 1e10, 523_400, 0));
        assertFalse("TP spent", StatLogic.ahead(1, 1_000, 50_000, 500_000, 523_400, 0));
        assertFalse("earned points first", StatLogic.ahead(1, 1_000, 50_000, 1e10, 523_400, 3));
    }
}
