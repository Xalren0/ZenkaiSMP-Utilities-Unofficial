package fr.zenkaismputilities.remind;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.List;
import org.junit.Test;

public class ReminderLogicTest {
    private static final long NOW = 1_000_000_000L, MIN = ReminderLogic.MINUTE;

    private static Reminder counting(int minutes, boolean repeat) {
        Reminder r = new Reminder("water", minutes, repeat);
        ReminderLogic.start(r, NOW);
        return r;
    }

    @Test
    public void onceThenPausedOrAgain() {
        Reminder once = counting(10, false), again = counting(5, true);
        List<Reminder> all = List.of(once, again);
        assertNull(ReminderLogic.due(all, NOW + 5 * MIN - 1));
        assertSame(again, ReminderLogic.due(all, NOW + 11 * MIN));
        ReminderLogic.told(again, NOW + 11 * MIN);
        assertSame(once, ReminderLogic.due(all, NOW + 11 * MIN));
        ReminderLogic.told(once, NOW + 11 * MIN);
        assertEquals(0, once.next);
        assertEquals(NOW + 16 * MIN, again.next);
        assertNull(ReminderLogic.due(all, NOW + 12 * MIN));
    }

    @Test
    public void afterAClosedGame() {
        Reminder once = counting(10, false), again = counting(5, true);
        long later = NOW + 600 * MIN;
        ReminderLogic.wake(List.of(once, again), later);
        assertSame(once, ReminderLogic.due(List.of(once, again), later));
        assertEquals(later + 5 * MIN, again.next);
    }

    @Test
    public void clockThatWentBack() {
        Reminder r = counting(10, false);
        ReminderLogic.due(List.of(r), NOW - 500 * MIN);
        assertEquals(NOW - 490 * MIN, r.next);
    }

    @Test
    public void typedInTheChat() {
        assertEquals(20, ReminderLogic.typed("20 my crops").minutes);
        assertEquals("my crops", ReminderLogic.typed(" 20  my   crops ").text);
        assertEquals(120, ReminderLogic.typed("2h boss").minutes);
        assertEquals(5, ReminderLogic.typed("5min boss").minutes);
        for (String bad : new String[] {"", "20", "my crops", "0 x", "-5 x", "9999 x", "25h x"}) assertNull(bad, ReminderLogic.typed(bad));
    }

    @Test
    public void written() {
        assertArrayEquals(new String[] {"water", ""}, ReminderLogic.lines("water"));
        assertArrayEquals(new String[] {"TIME TO EAT", "A SENZUWARMA"}, ReminderLogic.lines("TIME TO EAT A SENZUWARMA"));
        assertEquals("5 min", ReminderLogic.time(5));
        assertEquals("1 h 05", ReminderLogic.time(65));
        assertEquals("2 h", ReminderLogic.time(120));
        assertEquals(10, ReminderLogic.left(counting(10, false), NOW + 1));
        assertEquals(ReminderLogic.MAX_TEXT, ReminderLogic.clean("a".repeat(90)).length());
    }
}
