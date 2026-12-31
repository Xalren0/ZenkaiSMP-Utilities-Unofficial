package fr.zenkaismputilities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FlightLogicTest {
    @Test
    public void sansToucheLaHauteurNeBougePas() {
        assertEquals(0, FlightLogic.lift(0, false, false));
        assertEquals(0, FlightLogic.lift(0, true, true));
        assertEquals(0, FlightLogic.height(0), 0);
    }

    @Test
    public void monteDescendEtRevient() {
        int lift = 0;
        for (int i = 0; i < 50; i++) lift = FlightLogic.lift(lift, true, false);
        assertEquals(FlightLogic.MOST, lift);
        for (int i = 0; i < FlightLogic.MOST; i++) lift = FlightLogic.lift(lift, false, false);
        assertEquals(0, lift);
        for (int i = 0; i < 50; i++) lift = FlightLogic.lift(lift, false, true);
        assertEquals(-FlightLogic.MOST, lift);
    }

    @Test
    public void stableOnlyInTheChosenModes() {
        int both = StableFlight.BOTH, combat = StableFlight.COMBAT, search = StableFlight.SEARCH;
        assertFalse(FlightLogic.stable(false, both, combat, false, false, false));
        assertTrue(FlightLogic.stable(true, both, combat, false, false, false));
        assertTrue(FlightLogic.stable(true, both, search, false, false, false));
        assertTrue(FlightLogic.stable(true, combat, combat, false, false, false));
        assertFalse(FlightLogic.stable(true, combat, search, false, false, false));
        // Un appui coupe ; en mode maintien, seule la touche tenue coupe.
        assertFalse(FlightLogic.stable(true, both, combat, false, true, false));
        assertTrue(FlightLogic.stable(true, both, combat, true, true, false));
        assertFalse(FlightLogic.stable(true, both, combat, true, false, true));
    }
}
