package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.item.VaultLogic;
import org.junit.Test;
import static org.junit.Assert.*;

/** The return to time rifts, minute by minute: a single request, never from the fight, never endlessly. */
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
        assertFalse("nothing goes without a victory", rift.shouldFire(T, true, 1_000));
        rift.cleared(T);
        rift.teleport(T + 5_000, 0);
        assertFalse("terrain not loaded", rift.shouldFire(T + 5_000, false, 1_000));
        assertTrue(rift.shouldFire(T + 5_050, true, 1_000));
        assertFalse(rift.shouldFire(T + 5_100, true, 1_000));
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
    public void leavesThePlayerWhoGoesHome() {
        for (String go : new String[] {"home base", "home", "warp mine", "spawn", "lobbymap", "tpa Goku", "clan home"})
            assertTrue(go, RiftLogic.travels(go));
        for (String stay : new String[] {"homes", "exit", "nv", "ah sell 5", "craft", "clan", "sethome a"})
            assertFalse(stay, RiftLogic.travels(stay));
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.elsewhere(T + 10_000);
        rift.teleport(T + 13_000, 0);
        assertFalse("sent back from home", rift.shouldFire(T + 14_000, true, 1_000) || rift.covering(T + 14_000));
        rift.teleport(T + 60_000, 0);
        assertFalse("nor later", rift.shouldFire(T + 61_000, true, 1_000));
        // The /home was cancelled, then the player leaves normally.
        rift.cleared(T);
        rift.elsewhere(T + 1_000);
        rift.left(T + 5_000);
        rift.teleport(T + 7_000, 0);
        assertTrue(rift.shouldFire(T + 7_000, true, 1_000));
        // The player changes their mind while our request waits.
        rift.elsewhere(T + 7_500);
        assertFalse(rift.covering(T + 7_600) || rift.still(T + 7_600));
        assertFalse(rift.shouldRetry(T + 20_000, 5_000));
        // Before the automatic /exit.
        rift.cleared(T, 1_000);
        rift.elsewhere(T + 500);
        assertFalse(rift.shouldExit(T + 1_000));
    }

    @Test
    public void bossMovesBeforeTheExitDoNotCount() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T, 1_000);
        rift.teleport(T + 300, 0);
        assertFalse(rift.shouldFire(T + 400, true, 1_000));
        assertFalse(rift.shouldExit(T + 900));
        assertTrue(rift.shouldExit(T + 1_000));
        assertFalse(rift.shouldExit(T + 1_100));
        rift.teleport(T + 2_000, 0);
        assertTrue(rift.shouldFire(T + 2_000, true, 1_000));
    }

    @Test
    public void exitWithoutArrivalStillAsks() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T, 0);
        assertTrue(rift.shouldExit(T));
        assertFalse(rift.shouldFire(T + RiftLogic.EXIT_BLIND_MS, true, 1_000));
        assertTrue(rift.shouldFire(T + RiftLogic.EXIT_BLIND_MS + 1, true, 1_000));
    }

    @Test
    public void givesUpAfterAFewTries() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.teleport(T, 0);
        assertTrue(rift.shouldFire(T, true, 1_000));
        int again = 0;
        for (long now = T; now < T + 60_000; now += 50) if (rift.shouldRetry(now, 0)) again++;
        assertEquals(RiftLogic.MAX_TRIES - 1, again);
        assertFalse(rift.covering(T + 60_000));
    }

    private static RiftLogic cancelled() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.teleport(T, 0);
        assertTrue(rift.shouldFire(T, true, 1_000));
        rift.answer(RiftLogic.travel("Teleporting to warp 'timerifts' in 3s. Don't move."), T + 100);
        rift.answer(RiftLogic.travel("Teleport cancelled: you moved."), T + 1_000);
        return rift;
    }

    @Test
    public void waitsForThePlayerToStand() {
        RiftLogic rift = cancelled();
        for (long now = T + 1_000; now < T + 5_000; now += 50) assertFalse("still walking", rift.shouldRetry(now, 0));
        assertTrue(rift.shouldRetry(T + 5_000, RiftLogic.STAND_MS));
        assertFalse("a single request", rift.shouldRetry(T + 5_050, 450));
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
        assertFalse(rift.shouldFire(T + RiftLogic.ARMED_MS, true, 1_000));
        rift.cleared(T);
        rift.cancel();
        rift.teleport(T + 1, 0);
        assertFalse(rift.shouldFire(T + 1, true, 1_000));
    }

    @Test
    public void holdsThePlayerUntilArrival() {
        RiftLogic rift = new RiftLogic();
        rift.left(T);
        assertFalse("an /exit without a victory blocks nothing", rift.still(T + 1) || rift.covering(T + 1));
        rift.cleared(T);
        assertFalse(rift.still(T + 500));
        rift.left(T + 1_000);
        assertTrue(rift.still(T + 1_001));
        assertEquals(0, rift.alpha(T + 1_000), 0.001);
        assertEquals(1, rift.alpha(T + 1_000 + RiftLogic.LEAVE_MS), 0.001);
        rift.teleport(T + 2_000, 0);
        assertFalse("still falling", rift.shouldFire(T + 2_100, true, 100));
        assertTrue(rift.still(T + 2_100));
        assertTrue(rift.shouldFire(T + 2_500, true, 450));
        rift.answer(RiftLogic.travel("Teleporting to warp 'timerifts' in 3s. Don't move."), T + 2_600);
        for (long now = T + 1_001; now < T + 5_600; now += 50) assertTrue(rift.still(now) && rift.alpha(Math.max(now, T + 1_400)) == 1);
        rift.answer(RiftLogic.travel("Teleported to warp 'timerifts'."), T + 5_600);
        assertFalse(rift.still(T + 5_601));
        assertEquals(1, rift.alpha(T + 5_600), 0.001);
        assertEquals(0, rift.alpha(T + 5_600 + RiftLogic.SETTLE_MS + RiftLogic.FADE_MS), 0.001);
    }

    @Test
    public void neverWaitsForeverForTheGround() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.teleport(T, 0);
        assertFalse(rift.shouldFire(T + RiftLogic.LAND_MS - 1, true, 0));
        assertTrue(rift.shouldFire(T + RiftLogic.LAND_MS, true, 0));
    }

    @Test
    public void alwaysGivesTheKeysBack() {
        RiftLogic rift = new RiftLogic();
        rift.cleared(T);
        rift.left(T);
        assertFalse("the /exit did nothing", rift.still(T + RiftLogic.TIMEOUT_MS));
        rift.cleared(T);
        rift.teleport(T, 0);
        assertTrue(rift.shouldFire(T, true, 1_000));
        for (int i = 1; i < 60; i++) rift.answer(RiftLogic.travel("Teleporting to a in 9s. Don't move."), T + i * 1_000L);
        assertFalse(rift.still(T + RiftLogic.LOCK_MS));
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
        assertEquals(0, VaultLogic.retry(0));
        assertEquals(30_000, VaultLogic.retry(1));
        assertEquals(600_000, VaultLogic.retry(50));
    }
}
