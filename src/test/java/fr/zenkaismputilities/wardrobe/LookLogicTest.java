package fr.zenkaismputilities.wardrobe;

import java.util.Random;
import java.util.Set;
import org.junit.Test;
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

    /** Preset learnt ahead: nothing is visible, then three codes are enough. An older version hears nothing. */
    @Test
    public void learnedLookIsWornAtOnce() {
        Random random = new Random(3);
        for (int n = 0; n < 2000; n++) {
            int[] first = random.ints(4, 0, 256).toArray(), next = random.ints(4, 0, 256).toArray(),
                    other = random.ints(4, 0, 256).toArray();
            Set<Integer> known = new java.util.HashSet<>(Set.of(LookLogic.number(first, 9)));
            if (!LookLogic.clear(LookLogic.number(next, 9), known)) continue;
            known.add(LookLogic.number(next, 9));
            if (!LookLogic.clear(LookLogic.number(other, 9), known)) continue;
            LookLogic.Ear ear = new LookLogic.Ear();
            for (int code : LookLogic.encode(first, 9)) ear.hear(code, 9);
            for (int[] look : new int[][]{next, other}) {
                int before = -1;
                for (int code : LookLogic.announce(look, 9)) {
                    assertNotEquals(before, code);
                    assertTrue(LookLogic.speaks(code));
                    ear.hear(before = code, 9);
                    assertArrayEquals("shown too early", first, ear.look);
                }
            }
            for (int code : LookLogic.select(next, 9)) ear.hear(code, 9);
            assertArrayEquals(next, ear.look);
            ear.hear(LookLogic.REST, 9);
            assertArrayEquals(next, ear.look);
            for (int code : LookLogic.select(other, 9)) ear.hear(code, 9);
            assertArrayEquals(other, ear.look);
            for (int code : LookLogic.encode(first, 9)) ear.hear(code, 9);
            assertArrayEquals(first, ear.look);
        }
    }

    private static void say(LookLogic.Ear ear, int[] codes) {
        for (int code : codes) ear.hear(code, 9);
    }

    @Test
    public void hiddenLimbsAreHeard() {
        LookLogic.Ear ear = new LookLogic.Ear();
        for (int value = 0; value < LimbLogic.VALUES; value++) {
            int[] codes = LookLogic.limbs(value);
            for (int i = 0; i < codes.length; i++) {
                assertTrue(LookLogic.speaks(codes[i]));
                if (i > 0) assertNotEquals(codes[i - 1], codes[i]);
            }
            say(ear, codes);
            assertEquals(value, ear.limbs);
            assertNull(ear.look);
        }
    }

    /** A lost or changed code: nothing changes, and the next message goes through. */
    @Test
    public void brokenLimbMessageChangesNothing() {
        for (int value = 1; value < LimbLogic.VALUES; value++) {
            int[] codes = LookLogic.limbs(value);
            for (int lost = 1; lost < codes.length; lost++) {
                LookLogic.Ear ear = new LookLogic.Ear();
                say(ear, LookLogic.limbs(40));
                for (int i = 0; i < codes.length; i++) if (i != lost) ear.hear(codes[i], 9);
                assertTrue(value + " without " + lost, ear.limbs == 40 || ear.limbs == value);
                if (lost < codes.length - 1) assertEquals(40, ear.limbs);
                say(ear, new int[]{LookLogic.REST});
                say(ear, codes);
                assertEquals(value, ear.limbs);
            }
        }
    }

    /** Outfit and hidden parts in the same sending, cut anywhere then said again: each one arrives, without touching the other. */
    @Test
    public void limbsAndLookDoNotMix() {
        Random random = new Random(11);
        for (int n = 0; n < 3000; n++) {
            int[] look = random.ints(4, 0, 256).toArray(), next = random.ints(4, 0, 256).toArray();
            int first = random.nextInt(LimbLogic.VALUES), second = random.nextInt(LimbLogic.VALUES);
            LookLogic.Ear ear = new LookLogic.Ear();
            say(ear, LookLogic.limbs(first));
            say(ear, LookLogic.encode(look, 9));
            assertEquals(first, ear.limbs);
            assertArrayEquals(look, ear.look);
            int[] half = random.nextBoolean() ? LookLogic.encode(next, 9) : LookLogic.announce(next, 9);
            int cut = random.nextInt(half.length);
            say(ear, new int[]{LookLogic.REST});
            for (int i = 0; i < cut; i++) ear.hear(half[i], 9);
            say(ear, LookLogic.limbs(second));
            assertEquals(second, ear.limbs);
            assertArrayEquals(look, ear.look);
            if (LookLogic.clear(LookLogic.number(next, 9), Set.of(LookLogic.number(look, 9)))) {
                say(ear, LookLogic.announce(next, 9));
                say(ear, LookLogic.limbs(first));
                say(ear, LookLogic.select(next, 9));
                say(ear, LookLogic.limbs(second));
                assertArrayEquals(next, ear.look);
            }
            assertEquals(second, ear.limbs);
        }
    }

    /** Choices that follow the player: every value arrives, without touching the hidden parts nor the outfit, even with lost codes. */
    @Test
    public void traitsAreHeard() {
        LookLogic.Ear ear = new LookLogic.Ear();
        int[] look = {4, 0, 200, 7};
        say(ear, LookLogic.encode(look, 9));
        say(ear, LookLogic.limbs(40));
        for (int value = 0; value < Traits.VALUES; value++) {
            int[] codes = LookLogic.traits(value);
            for (int i = 1; i < codes.length; i++) assertNotEquals(codes[i - 1], codes[i]);
            int before = ear.traits;
            for (int lost = 1; lost < codes.length - 1; lost++) {
                for (int i = 0; i < codes.length; i++) if (i != lost) ear.hear(codes[i], 9);
                assertEquals(before, ear.traits);
            }
            say(ear, codes);
            assertEquals(value, ear.traits);
            assertEquals(40, ear.limbs);
            assertArrayEquals(look, ear.look);
        }
    }

    /** The 2.7 only accepts the values of the body parts: it must not take a choice for a hidden arm. */
    @Test
    public void olderVersionsIgnoreTraits() {
        for (int value = 0; value < Traits.VALUES; value++) assertFalse(LimbLogic.valid(Traits.VALUES | value));
    }

    /** Each Senzu is heard, changes nothing else, and says nothing to the 2.7. */
    @Test
    public void senzuwarma() {
        LookLogic.Ear ear = new LookLogic.Ear();
        say(ear, LookLogic.limbs(40));
        say(ear, LookLogic.traits(33));
        assertEquals(0, ear.senzuwarma);
        for (int pick : new int[]{2, 5, 1, 3, 4, 0}) {
            say(ear, LookLogic.senzuwarma(pick));
            assertEquals(pick, ear.senzuwarma);
            assertEquals(40, ear.limbs);
            assertEquals(33, ear.traits);
            assertFalse(LimbLogic.valid(LimbLogic.VALUES + pick));
        }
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

    /** An emote touches none of the other choices, and they never start an emote. */
    @Test
    public void emoteIsHeardAlone() {
        LookLogic.Ear ear = new LookLogic.Ear();
        say(ear, LookLogic.form(3));
        say(ear, LookLogic.emote(0x85));
        assertEquals(0x85, ear.emote);
        assertEquals(3, ear.form);
        say(ear, LookLogic.form(5));
        assertEquals(0x85, ear.emote);
        say(ear, LookLogic.emote(0));
        assertEquals(0, ear.emote);
        assertEquals(5, ear.form);
    }

    /** The pose held at rest is heard apart from a launched emote with the same number. */
    @Test
    public void stanceIsHeardAlone() {
        LookLogic.Ear ear = new LookLogic.Ear();
        say(ear, LookLogic.emote(0x85));
        for (int id : new int[]{8, 27, 127, 0}) {
            say(ear, LookLogic.stance(id));
            assertEquals(id, ear.stance);
            assertEquals(0x85, ear.emote);
            assertEquals(0, ear.form);
        }
    }

    /** The body shown over the form touches neither the Senzu, nor the choices, nor the body parts. */
    @Test
    public void formAppearanceIsHeard() {
        LookLogic.Ear ear = new LookLogic.Ear();
        say(ear, LookLogic.limbs(40));
        say(ear, LookLogic.senzuwarma(5));
        say(ear, LookLogic.traits(33));
        for (int number : new int[]{1, 7, LookLogic.FORM_COUNT - 1, 0}) {
            say(ear, LookLogic.form(number));
            assertEquals(number, ear.form);
            assertEquals(5, ear.senzuwarma);
            assertEquals(40, ear.limbs);
            assertEquals(33, ear.traits);
            assertFalse(LimbLogic.valid(LookLogic.FORMS + number));
        }
        say(ear, LookLogic.form(3));
        say(ear, LookLogic.form(LookLogic.FORM_COUNT));
        assertEquals(0, ear.form);
    }
}
