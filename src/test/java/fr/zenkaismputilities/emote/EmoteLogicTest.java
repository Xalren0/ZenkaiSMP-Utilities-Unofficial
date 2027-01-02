package fr.zenkaismputilities.emote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class EmoteLogicTest {
    @Test
    public void sameEmoteTwiceIsTwoMessages() {
        int first = EmoteLogic.say(5, 0), again = EmoteLogic.say(5, first);
        assertNotEquals(first, again);
        assertEquals(5, EmoteLogic.emote(first));
        assertEquals(5, EmoteLogic.emote(again));
        assertEquals(0, EmoteLogic.say(0, again));
    }

    @Test
    public void onlyLoopsStartAgain() {
        assertEquals(0.5, EmoteLogic.within(2.5, 2, true), 1e-9);
        assertEquals(2, EmoteLogic.within(2.5, 2, false), 1e-9);
        assertEquals(0, EmoteLogic.within(1, 0, true), 0);
    }

    @Test
    public void walkingAndFlyingGiveTheLegsBack() {
        assertEquals(1, EmoteLogic.legs(0, false), 0);
        assertEquals(0, EmoteLogic.legs(0.5f, false), 0);
        assertEquals(0, EmoteLogic.legs(0, true), 0);
    }

    @Test
    public void weightStaysBetweenNothingAndAll() {
        assertEquals(1, EmoteLogic.weight(0.9, 1, false), 0);
        assertEquals(0, EmoteLogic.weight(0.1, 1, true), 0);
    }

    /** The number of an emote is what the others hear: one each, and it must fit in the message. */
    @Test
    public void everyEmoteHasItsOwnNumber() {
        Set<Integer> numbers = new HashSet<>();
        Set<String> keys = new HashSet<>();
        for (Emote emote : EmoteList.all()) {
            assertTrue(emote.key(), numbers.add(emote.id()) && emote.id() > 0 && emote.id() <= EmoteLogic.MOST);
            assertTrue(emote.key(), keys.add(emote.key()));
        }
    }

    @Test
    public void basePoseGivesWayToEverything() {
        assertTrue(EmoteLogic.calm("base.idle") && EmoteLogic.calm("base.fly_idle") && EmoteLogic.calm("base.idle_ozaru") && EmoteLogic.calm("base.tail"));
        for (String busy : new String[]{"base.walk", "base.block", "base.ki_charge_saiyan", "base.eat", "base.fly_front", "base.fly_fast", "transf.ssj", "base.stunned"})
            assertFalse(busy, EmoteLogic.calm(busy));
        assertFalse(EmoteLogic.settled(1));
        assertTrue(EmoteLogic.settled(20));
    }

    /** Held for a long time: it must loop, and never be an attack. */
    @Test
    public void basePosesAreHeld() {
        for (Emote emote : EmoteList.stances()) {
            assertTrue(emote.key(), emote.loop() && !emote.attack());
            assertEquals(emote, EmoteList.stance(emote.id()));
        }
        assertNull(EmoteList.stance("kamehameha"));
        assertNull(EmoteList.stance(66));
        assertNull(EmoteList.stance(0));
    }
}
