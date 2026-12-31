package fr.zenkaismputilities.chat;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class HeartLogicTest {
    @Test
    public void brokenOnlyWhileIgnored() {
        assertFalse(HeartLogic.broken(List.of("Bob")));
        assertTrue(HeartLogic.broken(List.of("Bob", "off_")));
    }

    @Test
    public void stepsGoFromAliveToBroken() {
        assertEquals(0, HeartLogic.crack(0) + HeartLogic.split(0) + HeartLogic.fade(0) + HeartLogic.scribble(0, 0, 9), 0);
        assertEquals(3, HeartLogic.crack(1) + HeartLogic.split(1) + HeartLogic.fade(1), 0);
        for (int i = 0; i < 9; i++) assertEquals(1, HeartLogic.scribble(1, i, 9), 0.001);
        assertEquals(0xFF102030, HeartLogic.mix(0xFF102030, 0xFFFFFFFF, 0));
        assertEquals(0xFFFFFFFF, HeartLogic.mix(0xFF102030, 0xFFFFFFFF, 1));
    }
}
