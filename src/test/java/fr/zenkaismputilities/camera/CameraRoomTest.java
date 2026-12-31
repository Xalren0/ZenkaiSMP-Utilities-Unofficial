package fr.zenkaismputilities.camera;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CameraRoomTest {
    private static final double FRAME = 1 / 144.0;

    private static double run(CameraRoom room, double free, double seconds) {
        double last = 0;
        for (double t = 0; t < seconds; t += FRAME) last = room.next(free, FRAME);
        return last;
    }

    @Test
    public void neverBehindABlock() {
        CameraRoom room = new CameraRoom();
        for (int i = 0; i < 2000; i++) {
            double free = 0.6 + 0.4 * Math.sin(i * 0.37);
            assertTrue(room.next(free, FRAME) <= free + 1.0e-9);
        }
    }

    @Test
    public void grazingTheGroundDoesNotPump() {
        CameraRoom room = new CameraRoom();
        assertEquals(0.5, run(room, 0.5, 0.05), 1.0e-9);
        for (int i = 0; i < 20; i++) {
            assertEquals(0.5, run(room, 1, 0.3), 1.0e-9);
            assertEquals(0.5, run(room, 0.5, 0.05), 1.0e-9);
        }
    }

    /** The view goes up and down in less than a second: one or two returns, then it stays. */
    @Test
    public void waitsLongerWhenItKeepsTouching() {
        CameraRoom room = new CameraRoom();
        int returns = 0;
        for (int i = 0; i < 12; i++) {
            run(room, 0.5, 0.3);
            if (run(room, 1, 0.6) > 0.51) returns++;
        }
        assertTrue("returns: " + returns, returns <= 2);
        assertEquals(1, run(room, 1, 6), 0.01);
    }

    @Test
    public void comesAllTheWayBack() {
        CameraRoom room = new CameraRoom();
        run(room, 0.3, 0.1);
        double before = room.next(1, FRAME), most = 0;
        for (double t = 0; t < 4; t += FRAME) {
            double now = room.next(1, FRAME);
            assertTrue(now >= before - 1.0e-9);
            most = Math.max(most, now - before);
            before = now;
        }
        assertEquals(1, before, 0.01);
        assertTrue("no jerk: " + most, most < 0.02);
    }

    @Test
    public void withoutSmoothingItFollowsTheBlocks() {
        CameraRoom room = new CameraRoom();
        assertEquals(0.4, room.at(0.4), 0);
        assertEquals(1, room.at(1), 0);
    }
}
