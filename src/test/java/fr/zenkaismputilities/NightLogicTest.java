package fr.zenkaismputilities;

import org.junit.Test;

import static org.junit.Assert.*;

/** /nv après une téléportation : au plus deux fois, jamais quand la vision est là, jamais contre le choix du joueur. */
public class NightLogicTest {
    private static final long T = 1_000_000;

    /** Commandes envoyées de from à to. answer : la vision revient après ce nombre de /nv (0 : jamais). */
    private static int run(NightLogic night, long from, long to, int answer) {
        int sent = 0;
        for (long now = from; now < to; now += 50) if (night.ask(now, answer > 0 && sent >= answer, true)) sent++;
        return sent;
    }

    private static NightLogic lost() {
        NightLogic night = new NightLogic();
        night.ask(T, true, true);
        night.moved(T + 100);
        return night;
    }

    @Test
    public void offThenOn() {
        NightLogic night = lost();
        assertFalse(night.ask(T + 200, false, true));
        assertEquals(2, run(night, T + 200, T + 20_000, 2));
        assertEquals("une seule suffit parfois", 1, run(lost(), T + 200, T + 20_000, 1));
    }

    @Test
    public void nothingWithoutALoss() {
        assertEquals("jamais allumée", 0, run(new NightLogic(), T, T + 20_000, 0));
        NightLogic kept = lost();
        for (long now = T + 200; now < T + 10_000; now += 50) assertFalse(kept.ask(now, true, true));
        assertEquals("finie bien après la téléportation", 0, run(kept, T + 10_000, T + 30_000, 0));
        NightLogic typed = lost();
        typed.typed();
        assertEquals("éteinte par le joueur", 0, run(typed, T + 200, T + 20_000, 0));
    }

    @Test
    public void waitsForAFreeMoment() {
        NightLogic night = lost();
        for (long now = T + 200; now < T + 60_000; now += 50) assertFalse(night.ask(now, false, false));
        assertTrue(night.ask(T + 60_000, false, true));
    }

    @Test
    public void givesUp() {
        NightLogic night = new NightLogic();
        int sent = 0;
        for (int trip = 0; trip < 10; trip++) {
            long at = T + trip * 60_000L;
            night.ask(at, true, true);
            night.moved(at + 100);
            sent += run(night, at + 200, at + 50_000, 0);
        }
        assertEquals(2 * NightLogic.GIVE_UP, sent);
    }
}
