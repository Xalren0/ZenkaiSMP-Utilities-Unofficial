package fr.zenkaismputilities;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GuardTest {
    private int calls, stops;

    private void broken() {
        calls++;
        throw new IllegalStateException("essai");
    }

    @Test
    public void stopsAFeatureThatKeepsFailing() {
        Guard guard = new Guard("essai", this::broken);
        assertFalse(guard.run());
        assertFalse(guard.run());
        assertTrue("prévient le joueur à la dernière erreur", guard.run());
        assertFalse(guard.run());
        assertEquals("plus appelée", Guard.MOST, calls);
    }

    /** Une vente ou une cuisson en erreur s'arrête, mais le joueur peut la relancer. */
    @Test
    public void haltsAnEngineEachTime() {
        Guard guard = new Guard("vente", this::broken, () -> stops++);
        for (int i = 0; i < 5; i++) assertFalse(guard.run());
        assertEquals(5, calls);
        assertEquals(5, stops);
    }

    @Test
    public void survivesAStopThatFailsToo() {
        assertFalse(new Guard("vente", this::broken, this::broken).run());
        assertEquals(2, calls);
    }

    @Test
    public void survivesAMissingClass() {
        assertFalse(new Guard("essai", () -> { throw new NoClassDefFoundError("DragonMineZ"); }).run());
    }

    @Test
    public void leavesAHealthyFeatureAlone() {
        Guard guard = new Guard("essai", () -> calls++);
        for (int i = 0; i < 10; i++) assertFalse(guard.run());
        assertEquals(10, calls);
    }
}
