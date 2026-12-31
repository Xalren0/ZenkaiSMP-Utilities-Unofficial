package fr.zenkaismputilities;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NameLogicTest {
    private static String left(String line, boolean name, boolean tag) {
        int[] k = NameLogic.keep(line, "Off_", name, tag);
        return line.substring(k[0], k[1]) + line.substring(k[2], k[3]);
    }

    @Test
    public void partsAreHiddenSeparately() {
        String line = "\ue001 [ABC] Off_ \ue002";
        assertEquals(line, left(line, false, false));
        assertEquals("Off_", left(line, false, true));
        assertEquals("\ue001 [ABC]  \ue002", left(line, true, false));
        assertEquals("", left(line, true, true));
        // Grade sur sa propre ligne.
        assertEquals("\ue001", left("\ue001", true, false));
        assertEquals("", left("\ue001", false, true));
    }
}
