package fr.zenkaismputilities.item;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.Test;

public class VaultLogicTest {
    private static final List<Integer> OWNED = List.of(3, 1, 2, 4);

    @Test
    public void aStackIsAWholeOne() {
        assertFalse("nine items in nine slots are not one stack", VaultLogic.enough(1, 9, 0, false));
        assertTrue(VaultLogic.enough(1, 2, 1, false));
        assertTrue("one item asked", VaultLogic.enough(0, 1, 0, false));
        assertFalse("nothing to store", VaultLogic.enough(0, 0, 0, true));
        assertTrue("full inventory", VaultLogic.enough(9, 4, 2, true));
    }

    @Test
    public void theFirstVaultWithRoom() {
        assertEquals(1, VaultLogic.first(OWNED, Set.of(), Set.of(), List.of(0)));
        assertEquals(3, VaultLogic.first(OWNED, Set.of(1), Set.of(2), List.of(0)));
        assertEquals(0, VaultLogic.first(OWNED, Set.of(1, 2), Set.of(3, 4), List.of(0)));
        assertEquals(0, VaultLogic.first(OWNED, Set.of(), Set.of(), List.of()));
    }

    @Test
    public void aChosenVaultAndNoOther() {
        assertEquals(4, VaultLogic.first(OWNED, Set.of(), Set.of(), List.of(4)));
        // Full or not owned: it never goes elsewhere.
        assertEquals(0, VaultLogic.first(OWNED, Set.of(4), Set.of(), List.of(4)));
        assertEquals(0, VaultLogic.first(OWNED, Set.of(), Set.of(), List.of(9)));
        // Its own choice wins over the vaults left out.
        assertTrue(VaultLogic.takes(4, 4, Set.of(4)));
        assertFalse(VaultLogic.takes(4, 0, Set.of(4)));
        assertFalse(VaultLogic.takes(1, 4, Set.of()));
    }

    @Test
    public void severalDestinationsFollowEachOther() {
        assertEquals(1, VaultLogic.first(OWNED, Set.of(), Set.of(), List.of(0, 4)));
        assertEquals(4, VaultLogic.first(OWNED, Set.of(1, 2, 3), Set.of(), List.of(0, 4)));
    }

    @Test
    public void vaultsAreVisitedInOrder() {
        java.util.List<Integer> owned = java.util.List.of(4, 1, 3, 2);
        assertEquals(1, VaultLogic.after(owned, 0, java.util.Set.of()));
        assertEquals(3, VaultLogic.after(owned, 1, java.util.Set.of(2)));
        assertEquals(0, VaultLogic.after(owned, 4, java.util.Set.of()));
    }
}
