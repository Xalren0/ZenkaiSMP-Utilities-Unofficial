package fr.zenkaismputilities.session;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SleepLogicTest {
    @Test
    public void coresLeft() {
        assertEquals(0xFFFF0000L, SleepLogic.others(0xFFFFFFFFL, 0xFFFFL));
        assertEquals("all equal", 0, SleepLogic.others(0xFFFFL, 0));
        assertEquals("too few", 0, SleepLogic.others(0x3FL, 0xFL));
    }

    @Test
    public void worthOfAnOrb() {
        assertEquals(1500, SleepLogic.worth("Worth 1,500 TP"), 0);
        assertEquals(2_500_000, SleepLogic.worth("+2.5M TP each"), 0.1);
        assertEquals(300, SleepLogic.worth("300 TP"), 0);
        assertEquals(0, SleepLogic.worth("Right-click to trade for TP!"), 0);
    }

    @Test
    public void duration() {
        assertEquals("45 s", SleepLogic.time(45_900));
        assertEquals("12 min", SleepLogic.time(12 * 60_000));
        assertEquals("3 h 05", SleepLogic.time((3 * 60 + 5) * 60_000));
    }
}
