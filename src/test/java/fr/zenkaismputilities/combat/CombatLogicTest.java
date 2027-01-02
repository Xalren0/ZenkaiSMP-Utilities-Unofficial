package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.spell.SpellLogic;
import fr.zenkaismputilities.world.SagaLogic.Status;
import fr.zenkaismputilities.world.SagaLogic;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Fights: end of the cooldown, sagas, lock-on and technique wheel. */
public class CombatLogicTest {
    @Test
    public void fights() {
        FightLogic fight = new FightLogic();
        Map<String, Long> ready = new HashMap<>();
        assertNull(fight.read("You can fight again in 5h.", 0, ready));
        assertTrue("no fight seen", ready.isEmpty());
        assertEquals("christmas", fight.read("\u00a7cDefeat them all! (/christmas leave to give up)", 1_000, ready));
        assertTrue(fight.fighting(2_000));
        fight.read("You can fight again in 7h 25m.", 3_000, ready);
        assertFalse(fight.fighting(3_001));
        assertEquals(Long.valueOf(3_000 + 26_700_000), ready.get("christmas"));
        assertNull(FightLogic.due(ready, 3_000));
        assertEquals("christmas", FightLogic.due(ready, 3_000 + 26_700_000));
        assertNull(FightLogic.due(ready, 3_000 + 26_700_000));
        ready.put("christmas", 0L);
        assertNull("too old", FightLogic.due(ready, FightLogic.LATE_MS + 1));
        fight.read("Goku: Take a breather, champ! You can fight again in 10m.", 0, ready);
        assertEquals(Long.valueOf(600_000), ready.get(FightLogic.MONEY));
        ready.put("christmas", 5L);
        fight.read("Christmas fights left: 0/5", 0, ready);
        assertFalse(ready.containsKey("christmas"));
        assertNull(fight.read("<Goku> Defeat them all! (/christmas leave to give up)", 0, ready));
    }

    @Test
    public void sagas() {
        assertEquals(1, SagaLogic.front(new Status[]{Status.DONE, Status.NONE, Status.DONE}));
        assertEquals(-1, SagaLogic.front(new Status[]{Status.DONE}));
        assertTrue("abandoned", SagaLogic.holds(false, false, Status.ACTIVE, Status.NONE));
        assertTrue("failed", SagaLogic.holds(false, false, Status.NONE, Status.FAILED));
        assertTrue("stays held", SagaLogic.holds(true, false, Status.NONE, Status.NONE));
        assertFalse("button", SagaLogic.holds(true, true, Status.NONE, Status.FAILED));
        assertFalse("finished", SagaLogic.holds(true, false, Status.ACTIVE, Status.DONE));
        assertEquals("saiyan_saga", SagaLogic.saga("saiyan_saga:3"));
        assertNull(SagaLogic.saga("side"));
        assertNull(SagaLogic.saga(null));
        assertEquals("Defeat Raditz", SagaLogic.title("1. Defeat Raditz"));
        for (int i = 0; i < 10; i++) assertTrue(SagaLogic.retry(i) <= SagaLogic.retry(i + 1));
    }

    /** Lock-on view: same path at 30 and 240 frames per second, never past the target, and nothing abrupt right next to it. */
    @Test
    public void lockTurn() {
        double[] left = new double[2];
        int[] fps = {30, 240};
        for (int i = 0; i < 2; i++) {
            LockLogic.Turn turn = new LockLogic.Turn();
            double gap = 90, most = 0;
            for (int f = 0; f < fps[i] / 5; f++) {
                double moved = turn.step(gap, 1.0 / fps[i], LockLogic.ease(5));
                assertTrue(moved >= 0 && moved <= gap + 1e-9);
                gap -= moved;
                most = Math.max(most, moved * fps[i]);
            }
            left[i] = gap;
            assertTrue("speed " + most, most < 1_200);
        }
        assertEquals(left[0], left[1], 4);
        assertTrue(left[1] < 10);
        LockLogic.Turn close = new LockLogic.Turn();
        double swing = 0;
        // A very close enemy that goes from one side to the other on every tick.
        for (int f = 0; f < 60; f++) swing = Math.max(swing,
                Math.abs(close.step(f / 3 % 2 == 0 ? 90 : -90, 1 / 60.0, LockLogic.ease(0.3))));
        assertTrue("jerk " + swing, swing < 3);
    }

    @Test
    public void lock() {
        LockLogic lock = new LockLogic();
        lock.press(1_000, false, 300, false);
        assertEquals(LockLogic.Act.LOCK, lock.tick(1_010, false, true));
        assertEquals("the press that locks does not unlock", LockLogic.Act.NONE, lock.tick(2_000, true, true));
        lock.press(3_000, true, 300, false);
        assertEquals(LockLogic.Act.NONE, lock.tick(3_100, true, true));
        assertEquals(LockLogic.Act.UNLOCK, lock.tick(3_300, true, true));
        assertEquals(LockLogic.Act.NONE, lock.tick(3_350, true, true));
        lock.press(4_000, true, 300, false);
        assertEquals("released too early", LockLogic.Act.NONE, lock.tick(4_100, true, false));
        assertEquals(LockLogic.Act.NONE, lock.tick(4_400, true, false));
        lock.press(5_000, true, 0, false);
        assertEquals(LockLogic.Act.UNLOCK, lock.tick(5_000, true, false));
        lock.press(6_000, false, 0, false);
        assertEquals("nothing found", LockLogic.Act.NONE, lock.tick(6_000 + LockLogic.TRY, false, false));
        lock.press(8_000, true, 300, true);
        assertEquals(LockLogic.Act.NONE, lock.tick(8_100, true, true));
        assertEquals("short press: next target", LockLogic.Act.NEXT, lock.tick(8_150, true, false));
        assertEquals("only once", LockLogic.Act.NONE, lock.tick(8_200, true, false));
        lock.press(9_000, true, 300, true);
        assertEquals(LockLogic.Act.UNLOCK, lock.tick(9_300, true, true));
        assertEquals(LockLogic.Act.NONE, lock.tick(9_400, false, false));
        lock.press(10_000, false, 300, true);
        assertEquals("the press that locks does not change target", LockLogic.Act.NONE, lock.tick(10_100, true, false));
        assertTrue("in front before beside", LockLogic.rank(0, 8) < LockLogic.rank(90, 6));
        assertTrue("close before far", LockLogic.rank(20, 2) < LockLogic.rank(0, 20));
        assertTrue(LockLogic.gap(1, 10, 1) < 0);
        assertEquals(90, LockLogic.gap(0, 10, 0), 0.001);
    }

    @Test
    public void spells() {
        assertEquals("top", 0, SpellLogic.pick(0, -10, 8));
        assertEquals("right", 2, SpellLogic.pick(10, 0, 8));
        assertEquals("bottom", 4, SpellLogic.pick(0, 10, 8));
        assertEquals("left", 6, SpellLogic.pick(-10, 0, 8));
        assertEquals(0, SpellLogic.pick(-1, -100, 8));
        assertEquals(-1, SpellLogic.pick(0, 0, 8));
        assertEquals(-1, SpellLogic.pick(5, 5, 0));
        assertEquals(0, SpellLogic.slot("key.dragonminez.technique_slot_1"));
        assertEquals(7, SpellLogic.slot("key.dragonminez.technique_slot_8"));
        for (String key : new String[]{"key.dragonminez.technique_slot_9", "key.dragonminez.technique_slot_", "key.jump"})
            assertEquals(key, -1, SpellLogic.slot(key));
    }

    /** Lock-on resumed: the new form first, then the next one; an enemy still there is never replaced by another. */
    @Test
    public void lockComesBack() {
        assertEquals(LockLogic.Seek.SAME, LockLogic.seek(false, false, 0));
        assertEquals(LockLogic.Seek.SAME, LockLogic.seek(false, true, 9_000));
        assertEquals(LockLogic.Seek.STOP, LockLogic.seek(false, false, 10_000));
        assertEquals(LockLogic.Seek.FORM, LockLogic.seek(true, true, 500));
        assertEquals(LockLogic.Seek.NEXT, LockLogic.seek(true, true, 2_000));
        assertEquals(LockLogic.Seek.NEXT, LockLogic.seek(true, false, 0));
        assertEquals(LockLogic.Seek.STOP, LockLogic.seek(true, false, 10_000));
    }
}
