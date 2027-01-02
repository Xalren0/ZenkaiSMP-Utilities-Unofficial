package fr.zenkaismputilities.body;

import fr.zenkaismputilities.wardrobe.LongMail;
import org.junit.Test;
import static org.junit.Assert.*;

public class CourierTest {
    private final Courier courier = new Courier();
    private LongMail.Ear other = new LongMail.Ear();
    private long now;

    /** Lets time pass. Each piece takes 40 ticks; lose: one code in so many is not passed on. */
    private int pass(int ticks, int lose) {
        int said = 0, n = 0;
        for (int i = 0; i < ticks; i++, now++) {
            courier.tick(now);
            int[] piece = now % 40 == 0 ? courier.next() : null;
            if (piece == null) continue;
            for (int code : piece) {
                if (lose > 0 && ++n % lose == 0) continue;
                courier.heard(code);
                other.hear(code);
            }
            courier.said(now);
            said++;
        }
        return said;
    }

    @Test
    public void onlyTheLastStateOfAnEditIsSaid() {
        for (int i = 0; i < 100; i++, now++) {
            courier.want(new byte[][]{new byte[]{(byte) i, 1}, null, null, null}, now);
            courier.tick(now);
            assertNull(courier.next());
        }
        assertEquals(1, pass(400, 0));
        assertArrayEquals(new byte[]{99, 1}, other.content(Courier.LOOK));
        assertNull(other.content(Courier.DRAWING));
    }

    @Test
    public void newcomersAreToldTogether() {
        courier.want(new byte[][]{{7}, {8}, null, null}, now);
        courier.newcomer();
        assertEquals("those who were there heard the first message", 2, pass(1000, 0));
        other = new LongMail.Ear();
        int said = 0;
        for (int i = 0; i < 20; i++) {
            courier.newcomer();
            said += pass(120, 0);
        }
        assertEquals("one arrival after the other does not make it speak all the time", 2, said);
        assertArrayEquals(new byte[]{7}, other.content(Courier.LOOK));
        assertArrayEquals(new byte[]{8}, other.content(Courier.DRAWING));
    }

    @Test
    public void lostPiecesAreSaidAgainButNotForever() {
        byte[] long1 = new byte[61];
        java.util.Arrays.fill(long1, (byte) 0x5C);
        courier.want(new byte[][]{long1, null, null, null}, now);
        pass(3000, 50);
        assertArrayEquals(long1, other.content(Courier.LOOK));
        // A server that gives nothing back: four more tries, then silence.
        Courier alone = new Courier();
        alone.want(new byte[][]{new byte[]{1}, null, null, null}, 0);
        int said = 0;
        for (long t = 0; t < 5000; t++) {
            alone.tick(t);
            if (t % 40 != 0 || alone.next() == null) continue;
            alone.said(t);
            said++;
        }
        assertEquals(5, said);
    }

    @Test
    public void anotherServerHearsEverythingAgain() {
        courier.want(new byte[][]{new byte[]{1}, null, null, null}, now);
        pass(400, 0);
        other = new LongMail.Ear();
        courier.restart(now);
        pass(400, 0);
        assertArrayEquals(new byte[]{1}, other.content(Courier.LOOK));
    }

    /** A form on and off all the time: a few messages, and none for what is already known. */
    @Test
    public void transformingOftenDoesNotFillTheLine() {
        int said = 0;
        for (int i = 0; i < 60; i++) {
            courier.want(new byte[][]{{(byte) (i % 2)}, null, null, null}, now);
            said += pass(50, 0);
        }
        assertTrue("messages: " + said, said > 2 && said <= 15);
        courier.want(new byte[][]{{1}, null, null, null}, now);
        pass(600, 0);
        assertArrayEquals(new byte[]{1}, other.content(Courier.LOOK));
    }
}
