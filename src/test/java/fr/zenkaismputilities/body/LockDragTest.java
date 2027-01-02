package fr.zenkaismputilities.body;

import fr.zenkaismputilities.body.Lock.Field;
import org.junit.Test;
import static org.junit.Assert.*;

public class LockDragTest {
    /** Head turned by this angle, 12 pixels of the screen for one of its own. */
    private static LockDrag.Eye eye(double degrees) {
        double cos = Math.cos(Math.toRadians(degrees)), sin = Math.sin(Math.toRadians(degrees));
        return (x, y, z) -> new double[]{100 + 12 * (x * cos + z * sin), 100 - 12 * y, 12 * (x * sin - z * cos)};
    }

    private static Lock lock(boolean both) {
        return new Lock().set(Field.X, 1).set(Field.Y, 1.2).set(Field.Z, -4.1).set(Field.SIDE, 0).set(Field.OUT, 8).set(Field.TURN, 0)
                .set(Field.CURL, 0).set(Field.WIDE, 1.4).set(Field.DEEP, 1).set(Field.TALL, 3).set(Field.END, 0.5).set(Field.BOTH, both ? 1 : 0);
    }

    private static double off(Lock lock, int half, int handle, LockDrag.Eye eye, double x, double y) {
        double[] at = LockDrag.see(eye, LockDrag.point(lock, half, 7, handle));
        return Math.hypot(at[0] - x, at[1] - y);
    }

    @Test
    public void theHeldPointFollowsTheMouse() {
        for (int degrees : new int[]{0, 20, -50, 80}) for (int half = 1; half >= -1; half -= 2) for (int handle = 0; handle < 3; handle++) {
            LockDrag.Eye eye = eye(degrees);
            Lock lock = lock(true);
            if (!LockDrag.visible(eye, lock.around() * half)) continue;
            double[] at = LockDrag.see(eye, LockDrag.point(lock, half, 7, handle));
            // Ten pixels lower and a little aside, as a hand does.
            double x = at[0] + 3, y = at[1] + (handle == LockDrag.MIDDLE ? 0 : 10);
            Lock moved = LockDrag.drag(lock, half, 7, handle, eye, x, y);
            assertTrue(degrees + " " + half + " " + handle + ": " + off(moved, half, handle, eye, x, y), off(moved, half, handle, eye, x, y) < 4);
        }
    }

    @Test
    public void aStillMouseChangesNothingThatShows() {
        LockDrag.Eye eye = eye(25);
        Lock lock = lock(true);
        for (int handle = 0; handle < 3; handle++) {
            double[] at = LockDrag.see(eye, LockDrag.point(lock, 1, 7, handle));
            Lock same = LockDrag.drag(lock, 1, 7, handle, eye, at[0], at[1]);
            for (int other = 0; other < 3; other++) {
                double[] before = LockDrag.see(eye, LockDrag.point(lock, 1, 7, other));
                assertTrue(handle + " moved " + other, off(same, 1, other, eye, before[0], before[1]) < 3);
            }
        }
    }

    @Test
    public void bendingKeepsTheEnd() {
        LockDrag.Eye eye = eye(0);
        Lock lock = lock(false);
        double[] middle = LockDrag.see(eye, LockDrag.point(lock, 1, 7, LockDrag.MIDDLE)), end = LockDrag.see(eye, LockDrag.point(lock, 1, 7, LockDrag.TIP));
        Lock bent = LockDrag.drag(lock, 1, 7, LockDrag.MIDDLE, eye, middle[0] + 8, middle[1]);
        assertTrue(Math.abs(bent.get(Field.TURN)) > 20);
        assertTrue(off(bent, 1, LockDrag.TIP, eye, end[0], end[1]) < 8);
    }

    /** What the mouse holds is what is drawn: the corners of the lock are around its path. */
    @Test
    public void thePathIsTheOneThatIsDrawn() {
        for (int beard = 2; beard < Beard.BEARDS; beard++) for (Lock lock : Beard.locks(beard, 3)) {
            float[] shape = Beard.shape(Beard.OWN, 0, java.util.List.of(lock), 7, 7, false);
            double[][] path = Beard.path(lock, 1, 7);
            double[] tip = path[path.length - 1];
            double least = 99;
            for (int i = 0; i < shape.length; i += Beard.CORNER)
                least = Math.min(least, Math.sqrt(Math.pow(shape[i] * 16 - tip[0], 2) + Math.pow(shape[i + 1] * 16 - tip[1], 2)
                        + Math.pow(shape[i + 2] * 16 - tip[2], 2)));
            assertTrue(beard + ": " + least, least < 1.8);
        }
    }
}
