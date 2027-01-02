package fr.zenkaismputilities.wardrobe;

import java.util.List;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class LongMailTest {
    private static byte[] bytes(Random random, int length) {
        byte[] bytes = new byte[length];
        random.nextBytes(bytes);
        return bytes;
    }

    @Test
    public void everyLengthArrivesInAnyOrder() {
        Random random = new Random(4);
        for (int n = 0; n <= LongMail.MOST; n++) {
            byte[] content = bytes(random, n);
            int kind = n % LongMail.KINDS;
            List<int[]> says = LongMail.write(kind, content);
            java.util.Collections.shuffle(says, random);
            LongMail.Ear ear = new LongMail.Ear();
            int whole = 0;
            for (int[] say : says) {
                int before = -1;
                for (int code : say) {
                    assertNotEquals("the same code twice is heard once", before, code);
                    assertTrue(LookLogic.speaks(code));
                    if (ear.hear(before = code)) whole++;
                    ear.hear(code);
                }
            }
            assertEquals(1, whole);
            assertArrayEquals(content, ear.content(kind));
        }
    }

    /** A code lost anywhere never gives a wrong content, and saying the same again repairs it. */
    @Test
    public void lostCodeIsRepaired() {
        Random random = new Random(5);
        for (int n = 0; n < 3000; n++) {
            byte[] content = bytes(random, 1 + random.nextInt(60));
            LongMail.Ear ear = new LongMail.Ear();
            List<int[]> says = LongMail.write(1, content);
            for (int[] say : says) {
                int lost = random.nextInt(say.length);
                for (int i = 0; i < say.length; i++) if (i != lost) ear.hear(say[i]);
            }
            if (ear.content(1) != null) assertArrayEquals(content, ear.content(1));
            // Twice when a wrong piece had passed its check: it takes the others with it.
            for (int again = 0; again < 2 && ear.content(1) == null; again++)
                for (int[] say : says) if (again > 0 || !ear.has(say)) for (int code : say) ear.hear(code);
            assertArrayEquals(content, ear.content(1));
        }
    }

    /** The ears of the small messages, those of the 3.0 included, hear nothing in a long one, even when it stops halfway. */
    @Test
    public void smallMessagesAreNeverConfused() {
        Random random = new Random(6);
        for (int n = 0; n < 4000; n++) {
            LookLogic.Ear old = new LookLogic.Ear();
            for (int code : LookLogic.encode(new int[]{1, 2, 3, 4}, 9)) old.hear(code, 9);
            for (int code : LookLogic.limbs(5)) old.hear(code, 9);
            for (int[] say : LongMail.write(n % LongMail.KINDS, bytes(random, 1 + random.nextInt(LongMail.MOST)))) {
                int stop = n % 2 == 0 ? say.length : 1 + random.nextInt(say.length);
                for (int i = 0; i < stop; i++) old.hear(say[i], 9);
                old.hear(LookLogic.REST, 9);
                // The emotes have the same shape, with their own check.
                if (stop == 5) {
                    int first = LookLogic.digit(say[1]), second = say[2] == LookLogic.REPEAT ? first : LookLogic.digit(say[2]);
                    int third = say[3] == LookLogic.REPEAT ? second : LookLogic.digit(say[3]);
                    int fourth = say[4] == LookLogic.REPEAT ? third : LookLogic.digit(say[4]);
                    int check = LimbLogic.check(first << 4 | second), said = third << 4 | fourth;
                    assertTrue(said != check && said != (check ^ 0x5A) && said != (check ^ 0xA5));
                }
            }
            assertArrayEquals(new int[]{1, 2, 3, 4}, old.look);
            assertEquals(5, old.limbs);
            assertEquals(0, old.traits | old.senzuwarma | old.form);
        }
    }

    @Test
    public void longEarIgnoresSmallMessages() {
        LongMail.Ear ear = new LongMail.Ear();
        for (int value = 0; value < 256; value++) {
            int[][] says = {LookLogic.limbs(value), LookLogic.encode(new int[]{value, 1, 2, value}, 9),
                    LookLogic.announce(new int[]{value, 1, 2, value}, 9), LookLogic.select(new int[]{value, 0, 0, 0}, 9)};
            for (int[] say : says) for (int code : say) assertFalse(ear.hear(code));
            ear.hear(LookLogic.REST);
        }
        for (int kind = 0; kind < LongMail.KINDS; kind++) assertNull(ear.content(kind));
    }
}
