package fr.zenkaismputilities.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SessionLogicTest {
    private static final long START = 1_000_000_000L, SECOND = 1000;

    @Test
    public void gainsAndExpensesAreCountedApart() {
        SessionLogic.Meter money = new SessionLogic.Meter();
        money.read(1000, START);
        money.read(1500, START + SECOND);
        money.read(1200, START + 2 * SECOND);
        assertEquals(500, money.gained, 0);
        assertEquals(300, money.spent, 0);
    }

    @Test
    public void aLobbyChangeIsNotAnExpense() {
        SessionLogic.Meter money = new SessionLogic.Meter();
        money.read(5000, START);
        money.read(0, START + SECOND);
        money.read(0, START + 4 * SECOND);
        money.read(5000, START + 6 * SECOND);
        assertEquals(0, money.gained, 0);
        assertEquals(0, money.spent, 0);
        // Really spent to the last coin.
        for (int i = 0; i <= 12; i++) money.read(0, START + (10 + i) * SECOND);
        assertEquals(5000, money.spent, 0);
    }

    @Test
    public void theFirstAnswerOfTheServerIsNotAGain() {
        SessionLogic.Meter money = new SessionLogic.Meter();
        money.read(0, START);
        money.read(0, START + 2 * SECOND);
        money.read(1_200_000_000, START + 3 * SECOND);
        assertEquals(0, money.gained, 0);
        money.read(1_200_000_500, START + 4 * SECOND);
        assertEquals(500, money.gained, 0);
        // A new player really has nothing: the first coins count.
        SessionLogic.Meter poor = new SessionLogic.Meter();
        for (int i = 0; i <= 11; i++) poor.read(0, START + i * SECOND);
        poor.read(300, START + 12 * SECOND);
        assertEquals(300, poor.gained, 0);
    }

    @Test
    public void thePaceWaitsAMinuteThenFollowsTheLastQuarter() {
        SessionLogic.Meter mastery = new SessionLogic.Meter();
        for (int i = 0; i <= 30; i++) mastery.read(i, START + i * SECOND);
        assertEquals(0, mastery.perHour(START + 30 * SECOND), 0);
        for (int i = 31; i <= 120; i++) mastery.read(i, START + i * SECOND);
        assertEquals(3600, mastery.perHour(START + 120 * SECOND), 40);
        assertEquals(80 * SECOND, mastery.before(200, START + 120 * SECOND), 2 * SECOND);
        // An hour without anything: the pace falls to zero and there is no end in sight.
        for (int i = 0; i <= 3600; i += 10) mastery.read(120, START + (120 + i) * SECOND);
        assertEquals(0, mastery.perHour(START + 3720 * SECOND), 0);
        assertEquals(-1, mastery.before(200, START + 3720 * SECOND));
        assertEquals(-1, mastery.before(100, START + 3720 * SECOND));
    }

    @Test
    public void damagedValuesAreIgnored() {
        SessionLogic.Meter tp = new SessionLogic.Meter();
        tp.read(Double.NaN, START);
        tp.read(-3, START);
        assertTrue(!tp.known());
    }

    @Test
    public void texts() {
        assertEquals("1h 05m", SessionLogic.time(65 * 60_000L));
        assertEquals("4m 09s", SessionLogic.time(249_000));
        assertEquals("1s", SessionLogic.time(300));
        assertEquals("0s", SessionLogic.time(-5));
        assertEquals("950", SessionLogic.amount(950));
        assertEquals("12.4K", SessionLogic.amount(12_400));
        assertEquals("1M", SessionLogic.amount(999_900));
        assertEquals("3.05M", SessionLogic.amount(3_050_000));
        assertEquals("120B", SessionLogic.amount(120e9));
        assertEquals("0.2", SessionLogic.amount(0.22));
        assertEquals(7_200_000L, SessionLogic.nextHour(3_600_000L));
        assertEquals(7_200_000L, SessionLogic.nextHour(7_199_999L));
    }
}
