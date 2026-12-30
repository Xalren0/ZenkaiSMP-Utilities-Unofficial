package fr.zenkaismputilities;

import org.junit.Test;

import java.util.Random;
import java.util.Set;

import static org.junit.Assert.*;

public class LookLogicTest {
    @Test
    public void messageIsHeardAndNeverRepeatsACode() {
        Random random = new Random(7);
        for (int n = 0; n < 2000; n++) {
            int[] look = n == 0 ? new int[]{0, 0, 0, 0} : n == 1 ? new int[]{255, 255, 255, 255} : random.ints(4, 0, 256).toArray();
            int[] codes = LookLogic.encode(look, 99);
            LookLogic.Ear ear = new LookLogic.Ear();
            int before = LookLogic.REST;
            for (int code : codes) {
                assertNotEquals(before, code);
                assertTrue(LookLogic.speaks(code) && code != 16 && code > 9 && code < 32);
                ear.hear(code, 99);
                ear.hear(code, 99);
                before = code;
            }
            assertArrayEquals(look, ear.look);
        }
    }

    @Test
    public void lostCodeOrOtherListChangesNothing() {
        int[] codes = LookLogic.encode(new int[]{1, 20, 33, 4}, 5);
        LookLogic.Ear ear = new LookLogic.Ear();
        for (int i = 0; i < codes.length; i++) if (i != 4) ear.hear(codes[i], 5);
        ear.hear(LookLogic.REST, 5);
        assertNull(ear.look);
        for (int code : codes) ear.hear(code, 6);
        assertNull(ear.look);
        for (int code : codes) ear.hear(code, 5);
        assertArrayEquals(new int[]{1, 20, 33, 4}, ear.look);
    }

    @Test
    public void lentPieceStaysLocked() {
        LookLogic.Held held = new LookLogic.Held();
        Set<String> piece = Set.of("a#2"), none = Set.of();
        assertTrue(held.update(piece, none, 0).isEmpty());
        assertTrue(held.update(none, piece, 100_000).isEmpty());
        assertTrue(held.update(none, none, 120_000).isEmpty());
        assertTrue(held.update(piece, none, 200_000).isEmpty());
        assertTrue(held.update(none, piece, 370_000).isEmpty());
        assertEquals(piece, held.update(piece, none, 380_000));
        assertTrue(new LookLogic.Held().update(none, piece, 900_000).isEmpty());
    }

    @Test
    public void purchases() {
        assertEquals("Demon GI (Piccolo)", LookLogic.gems("Purchased Demon GI (Piccolo) for 400 Gems."));
        assertNull(LookLogic.gems("Purchased Race Reset for 630000 ? Dungeon Coin!"));
        assertEquals("Goku GI Boots", LookLogic.market("\u2714 Bought 1x Goku GI Boots for $60,000 \u2014 pick it up in /market stash."));
        assertNull(LookLogic.market("Someone: Bought 1x Goku GI Boots for $1"));
    }
}
