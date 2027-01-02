package fr.zenkaismputilities.item;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BreakLogicTest {
    private static final long MINUTE = 60_000L, START = 1_800_000_000_000L;

    private static long play(BreakLogic logic, long from, int minutes) {
        for (int i = 0; i <= minutes; i++) logic.play(from + i * MINUTE);
        return from + minutes * MINUTE;
    }

    @Test
    public void everyTwoHoursInARow() {
        BreakLogic logic = new BreakLogic();
        long now = play(logic, START, 119);
        assertEquals(0, logic.due(2), 0);
        now = play(logic, now, 1);
        assertEquals(2, logic.due(2), 1e-9);
        // In a fight: still due a little later, then once only.
        now = play(logic, now, 5);
        assertTrue(logic.due(2) > 2);
        logic.told();
        assertEquals(0, logic.due(2), 0);
        play(logic, now, 120);
        assertTrue(logic.due(2) > 4);
    }

    @Test
    public void aLobbyChangeCountsButARealBreakStartsAgain() {
        BreakLogic logic = new BreakLogic();
        long now = play(logic, START, 100);
        now = play(logic, now + 2 * MINUTE, 18);
        assertEquals(2, logic.due(2), 1e-9);
        play(logic, now + BreakLogic.AWAY + 1, 30);
        assertEquals(0, logic.due(1), 0);
    }

    @Test
    public void shortHours() {
        assertEquals("2", BreakLogic.hours(2.1));
        assertEquals("2.5", BreakLogic.hours(2.4));
    }
}
