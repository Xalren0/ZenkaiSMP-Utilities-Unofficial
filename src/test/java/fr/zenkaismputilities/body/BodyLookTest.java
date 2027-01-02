package fr.zenkaismputilities.body;

import fr.zenkaismputilities.wardrobe.LongMail;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class BodyLookTest {
    private static BodyLook random(Random random) {
        BodyLook look = new BodyLook();
        for (int i = random.nextInt(BodyLook.LAYERS + 1); i > 0; i--) {
            BodyLook.Layer layer = new BodyLook.Layer(Motif.of(random.nextInt(Motif.COUNT)));
            layer.region = random.nextInt(6);
            layer.turn = random.nextInt(256);
            layer.height = random.nextInt(64);
            layer.size = random.nextInt(16);
            layer.angle = random.nextInt(32);
            layer.ink = random.nextInt(16);
            layer.color = random.nextBoolean() ? BodyLook.AUTO : random.nextInt(0x1000000);
            layer.flip = random.nextBoolean();
            layer.both = random.nextBoolean();
            look.layers.add(layer);
        }
        look.beard = random.nextInt(Beard.BEARDS);
        look.moustache = random.nextInt(Beard.MOUSTACHES);
        look.length = random.nextInt(16);
        look.volume = random.nextInt(16);
        look.hideServer = random.nextBoolean();
        look.hideOwn = random.nextBoolean();
        look.tall = 75 + random.nextInt(51);
        look.wide = 75 + random.nextInt(51);
        look.shoulders = 75 + random.nextInt(51);
        return look;
    }

    @Test
    public void looksFitInAMessageAndComeBackTheSame() {
        Random random = new Random(1);
        for (int n = 0; n < 2000; n++) {
            byte[] bytes = random(random).bytes();
            assertTrue(bytes.length <= LongMail.MOST);
            assertArrayEquals(bytes, BodyLook.read(bytes).bytes());
        }
    }

    /** What another player sends is never trusted: no error, and nothing outside its bounds. */
    @Test
    public void anyBytesAreHarmless() {
        Random random = new Random(2);
        for (int n = 0; n < 5000; n++) {
            byte[] bytes = new byte[random.nextInt(80)];
            random.nextBytes(bytes);
            BodyLook look = BodyLook.read(bytes);
            if (look != null && n % 50 == 0) BodyPaint.sheet(look, n % 2 == 0, layer -> BodyPaint.drawing(new byte[Drawing.BYTES]));
            if (look != null) Beard.shape(look.beard, look.moustache, java.util.List.of(), look.length, look.volume, false);
            byte[] points = Drawing.unpack(bytes);
            assertTrue(points == null || points.length == Drawing.BYTES);
        }
    }

    @Test
    public void drawingsFitInAMessage() {
        Random random = new Random(3);
        for (int n = 0; n < 300; n++) {
            byte[] points = new byte[Drawing.BYTES];
            if (n % 3 == 0) random.nextBytes(points);
            else for (int i = 0; i < n; i++) Drawing.set(points, random.nextInt(32), random.nextInt(32), true);
            byte[] packed = Drawing.pack(points);
            assertTrue(packed.length <= LongMail.MOST);
            assertArrayEquals(points, Drawing.unpack(packed));
        }
    }

    @Test
    public void everyMotifHasItsImageAndEveryLayerPaints() throws Exception {
        Path images = Path.of(System.getProperty("sources"), "../resources/assets/zenkaismp_utilities/textures/body");
        for (int i = 1; i < Motif.COUNT; i++) assertTrue(Motif.of(i).name(), Files.exists(images.resolve(Motif.of(i).file() + ".png")));
        byte[] full = new byte[Drawing.BYTES];
        java.util.Arrays.fill(full, (byte) -1);
        BodyPaint.Mask mask = BodyPaint.drawing(full);
        for (int i = 0; i < Motif.COUNT; i++) {
            BodyLook look = new BodyLook();
            look.layers.add(new BodyLook.Layer(Motif.of(i)));
            int inked = 0;
            for (int argb : BodyPaint.sheet(look, false, layer -> mask)) if (argb >>> 24 > 128) inked++;
            assertTrue(Motif.of(i).name(), inked > 100);
        }
    }

    @Test
    public void shapesAreWholeAndStayNearTheHead() {
        for (int beard = 0; beard < Beard.BEARDS; beard++) for (int moustache = 0; moustache < Beard.MOUSTACHES; moustache++) {
            for (int size = 0; size < 16; size += 5) {
                float[] shape = Beard.shape(beard, moustache, java.util.List.of(), size, 15 - size, size == 5);
                assertEquals(0, shape.length % (Beard.CORNER * 4));
                assertEquals(beard <= Beard.STUBBLE && moustache == 0, shape.length == 0);
                for (int i = 0; i < shape.length; i++) assertTrue(beard + " " + moustache, Math.abs(shape[i])
                        < (i % Beard.CORNER == 4 ? 3 : i % Beard.CORNER == 10 ? Sway.GROUPS : 2));
            }
        }
    }

    /** A beard made by a player: any bytes give locks with a place and a size, and the same bytes again. */
    @Test
    public void locksComeBackTheSame() {
        Random random = new Random(8);
        for (int n = 0; n < 2000; n++) {
            byte[] bytes = new byte[random.nextInt(Lock.MOST + 1) * Lock.BYTES];
            random.nextBytes(bytes);
            // The last three bits of a lock say nothing.
            for (int i = Lock.BYTES - 1; i < bytes.length; i += Lock.BYTES) bytes[i] &= (byte) 0xF8;
            java.util.List<Lock> locks = Lock.read(bytes);
            assertArrayEquals(bytes, Lock.write(locks));
            assertTrue(bytes.length <= LongMail.MOST);
            float[] shape = Beard.shape(Beard.OWN, 0, locks, n % 16, n % 16, n % 2 == 0);
            for (int i = 0; i < shape.length; i++) assertTrue(Math.abs(shape[i]) < (i % Beard.CORNER == 10 ? Sway.GROUPS : 8));
        }
        assertNull(Lock.read(new byte[Lock.BYTES + 1]));
        assertNull(Lock.read(new byte[(Lock.MOST + 1) * Lock.BYTES]));
    }

    /** Every ready-made beard can be taken as a start, and stays as it was. From afar, it is much lighter. */
    @Test
    public void readyMadeBeardsAreMadeOfLocks() {
        int near = 0, far = 0;
        for (int beard = 0; beard < Beard.BEARDS; beard++) for (int moustache = 0; moustache < Beard.MOUSTACHES; moustache++) {
            java.util.List<Lock> locks = Beard.locks(beard, moustache);
            assertTrue(beard + " " + moustache, locks.size() <= Lock.MOST);
            java.util.List<Lock> read = Lock.read(Lock.write(locks));
            assertArrayEquals(Beard.shape(beard, moustache, java.util.List.of(), 7, 7, false), Beard.shape(Beard.OWN, 0, read, 7, 7, false), 0);
            near = Math.max(near, Beard.shape(beard, moustache, java.util.List.of(), 7, 7, false).length / (4 * Beard.CORNER));
            far = Math.max(far, Beard.shape(beard, moustache, java.util.List.of(), 7, 7, true).length / (4 * Beard.CORNER));
        }
        assertTrue("faces: " + near + ", " + far, near < 400 && far * 2 < near);
    }

    @Test
    public void locksSlideAlongTheFace() {
        for (double around = -7.5; around <= 7.5; around += 0.25) for (double away = 0; away < 0.3; away += 0.1) {
            Lock lock = new Lock();
            lock.place(around, away);
            assertEquals(around, lock.around(), 0.06);
            assertEquals(away, lock.away(), 0.06);
        }
    }
}
