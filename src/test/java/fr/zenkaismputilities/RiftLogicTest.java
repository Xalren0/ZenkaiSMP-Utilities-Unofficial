package fr.zenkaismputilities;

import org.junit.Test;

import static org.junit.Assert.*;

/** Le retour aux timerifts, minute par minute : une seule demande, jamais depuis le combat, jamais sans fin. */
public class RiftLogicTest {
    private static final long T = 1_000_000;

    @Test
    public void readsTheServer() {
        assertTrue(RiftLogic.isCleared("\u00a7a[Rift] \u00a7fYou cleared the \u00a7dTime Rift: Cell\u00a7f in 0:23!"));
        assertFalse(RiftLogic.isCleared("<Goku> [Rift] You cleared the Time Rift: Cell"));
        assertEquals("Cell", RiftLogic.opened("The Time Rift: Cell is now OPEN! Head to /warp timerift now"));
        assertNull(RiftLogic.opened("\uE001 \uE002 Goku \u00bb The Time Rift: Cell is now OPEN! Head to /warp timerift"));
        assertEquals(3, RiftLogic.travel("Teleporting to timerifts in 3s. Don't move.").seconds());
        assertEquals(RiftLogic.Trip.DONE, RiftLogic.travel("Teleported to timerifts").trip());
        assertEquals(RiftLogic.Trip.CANCELLED, RiftLogic.travel("Teleport cancelled: you moved").trip());
        assertNull(RiftLogic.travel("Goku \u00bb Teleported to timerifts"));
    }

    @Test
    public void goesBackOnce() {
        RiftLogic rift = new RiftLogic();
        assertFalse(rift.covering(T));
        rift.teleport(T, 0);
        assertFalse("sans victoire, rien ne part", rift.shouldFire(T, true));
        rift.cleared(T);
        rift.teleport(T + 5_000, 0);
        assertFalse("terrain pas chargé", rift.shouldFire(T + 5_000, false));
        assertTrue(rift.shouldFire(T + 5_050, true));
        assertFalse(rift.shouldFire(T + 5_100, true));
        assertTrue(rift.waiting(T + 5_100) && rift.covering(T + 5_100));
        rift.answer(RiftLogic.travel("Teleporting to timerifts in 3s. Don't move."), T + 5_200);
        assertTrue(rift.still(T + 7_000));
        assertFalse(rift.shouldRetry(T + 8_000, 5_000));
        rift.answer(RiftLogic.travel("Teleported to timerifts"), T + 8_300);
        assertFalse(rift.still(T + 8_300));
        assertEquals(1, rift.progress(T + 8_300 + RiftLogic.SETTLE_MS), 0.001);
        assertFalse(rift.covering(T + 8_300 + RiftLogic.SETTLE_MS));
    }

    @Test
    public void bossMovesBeforeTheExitDoNotCount() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T, 1_000);
        rift.teleport(T + 300, 0);
        assertFalse(rift.shouldFire(T + 400, true));
        assertFalse(rift.shouldExit(T + 900));
        assertTrue(rift.shouldExit(T + 1_000));
        assertFalse(rift.shouldExit(T + 1_100));
        rift.teleport(T + 2_000, 0);
        assertTrue(rift.shouldFire(T + 2_000, true));
    }

    @Test
    public void exitWithoutArrivalStillAsks() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T, 0);
        assertTrue(rift.shouldExit(T));
        assertFalse(rift.shouldFire(T + RiftLogic.EXIT_BLIND_MS, true));
        assertTrue(rift.shouldFire(T + RiftLogic.EXIT_BLIND_MS + 1, true));
    }

    @Test
    public void givesUpAfterFiveTries() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.teleport(T, 0);
        assertTrue(rift.shouldFire(T, true));
        int again = 0;
        for (long now = T; now < T + 60_000; now += 50) if (rift.shouldRetry(now, 0)) again++;
        assertEquals(RiftLogic.MAX_TRIES - 1, again);
        assertFalse(rift.covering(T + 60_000));
    }

    private static RiftLogic cancelled() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.teleport(T, 0);
        assertTrue(rift.shouldFire(T, true));
        rift.answer(RiftLogic.travel("Teleporting to warp 'timerifts' in 3s. Don't move."), T + 100);
        rift.answer(RiftLogic.travel("Teleport cancelled: you moved."), T + 1_000);
        return rift;
    }

    @Test
    public void waitsForThePlayerToStand() {
        RiftLogic rift = cancelled();
        for (long now = T + 1_000; now < T + 5_000; now += 50) assertFalse("il marche encore", rift.shouldRetry(now, 0));
        assertTrue(rift.shouldRetry(T + 5_000, RiftLogic.STAND_MS));
        assertFalse("une seule demande", rift.shouldRetry(T + 5_050, 450));
    }

    @Test
    public void letsAWalkingPlayerGo() {
        RiftLogic rift = cancelled();
        for (long now = T + 1_000; now < T + 1_100 + RiftLogic.MOVING_MS; now += 50) assertFalse(rift.shouldRetry(now, 0));
        assertFalse(rift.shouldRetry(T + 30_000, 5_000));
    }

    @Test
    public void oldVictoriesAreForgotten() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.teleport(T + RiftLogic.ARMED_MS, 0);
        assertFalse(rift.shouldFire(T + RiftLogic.ARMED_MS, true));
        rift.cleared(T);
        rift.cancel();
        rift.teleport(T + 1, 0);
        assertFalse(rift.shouldFire(T + 1, true));
    }

    @Test
    public void vaults() {
        assertTrue(VaultLogic.isMenu("\u00a7lPersonal Vaults "));
        assertTrue(VaultLogic.isVault("Vault #3", false, -1));
        assertTrue(VaultLogic.isVault("Loot", false, VaultLogic.CLICK_MS));
        assertTrue(VaultLogic.isVault("Page 2", true, -1));
        assertFalse(VaultLogic.isVault("Chest", false, -1));
        assertFalse(VaultLogic.isVault("Chest", false, VaultLogic.CLICK_MS + 1));
        assertFalse(VaultLogic.isVault("Personal Vaults", true, 0));
    }
}
