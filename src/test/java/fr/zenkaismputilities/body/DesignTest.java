package fr.zenkaismputilities.body;

import fr.zenkaismputilities.wardrobe.LongMail;
import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.Test;
import static org.junit.Assert.*;

public class DesignTest {
    static BodyPaint.Mask full() {
        byte[] ink = new byte[64];
        Arrays.fill(ink, (byte) -1);
        return new BodyPaint.Mask(8, 8, ink, ink.clone(), null);
    }

    private static Design any(Random random, int count) {
        Design design = new Design();
        for (int i = 0; i < count; i++) {
            Design.Piece piece = new Design.Piece(random.nextInt(128));
            piece.x = random.nextInt(128);
            piece.y = random.nextInt(128);
            piece.wide = random.nextInt(32);
            piece.tall = random.nextInt(32);
            piece.angle = random.nextInt(64);
            piece.color = random.nextInt(3) > 0 ? random.nextInt(17) : Design.free(0x101010 * random.nextInt(14));
            piece.repeat = random.nextInt(8);
            piece.flip = random.nextBoolean();
            design.pieces.add(piece);
        }
        return design;
    }

    @Test
    public void whatIsSentIsWhatWasMade() {
        Random random = new Random(1);
        for (int n = 0; n < 500; n++) {
            Map<Integer, Design> worn = new TreeMap<>();
            for (int i = 0; i < 3; i++) worn.put(random.nextInt(16), any(random, 1 + random.nextInt(16)));
            byte[][] parts = Design.mail(worn, LongMail.MOST);
            for (byte[] part : parts) assertTrue(part == null || part.length <= LongMail.MOST);
            Map<Integer, Design> read = Design.read(parts[0], parts[1]);
            assertArrayEquals(Design.write(worn), Design.write(read));
        }
    }

    @Test
    public void twoPartsOfDifferentDesignsAreNotMixed() {
        Random random = new Random(2);
        byte[][] a = Design.mail(Map.of(0, any(random, 24), 1, any(random, 24)), LongMail.MOST), b = Design.mail(Map.of(0, any(random, 24), 1,
                any(random, 24)), LongMail.MOST);
        assertNull(Design.read(a[0], b[1]));
        assertNull(Design.read(a[0], null));
        assertEquals(2, Design.read(b[0], b[1]).size());
        assertTrue(Design.fits(Map.of(0, any(random, Design.MOST)), LongMail.MOST));
        assertFalse(Design.fits(Map.of(0, any(random, Design.MOST), 1, any(random, 24)), LongMail.MOST));
        assertNull(Design.mail(Map.of(), LongMail.MOST)[0]);
    }

    @Test
    public void codesAreReadBackAndOtherTextsRefused() {
        Random random = new Random(3);
        for (int n = 1; n <= Design.MOST; n++) {
            Design design = any(random, n);
            assertArrayEquals(design.bytes(), Design.read("my tattoo: " + design.code() + " !").bytes());
            String code = design.code();
            assertNull(Design.read(code.substring(0, code.length() - 4)));
        }
        for (String text : new String[]{null, "", "hello", "ZTAT2-", "ZTAT2-%%%", "ZTAT2-AAAA", "ZTAT2-fwAA"}) assertNull(Design.read(text));
    }

    /** A design drawn before the free colors, as it was kept: slot, number of shapes, shapes. */
    @Test
    public void olderDesignsAreRead() {
        Design design = any(new Random(4), 5);
        for (Design.Piece piece : design.pieces) piece.color = Math.min(Design.ERASER, piece.color);
        byte[] bytes = design.bytes(), kept = new byte[bytes.length + 1];
        kept[0] = 3;
        kept[1] = 5;
        System.arraycopy(bytes, 1, kept, 2, bytes.length - 1);
        assertArrayEquals(bytes, Design.read(kept).get(3).bytes());
    }

    @Test
    public void tooManyColorsTakeTheNearest() {
        Design design = any(new Random(5), 20);
        for (int i = 0; i < 20; i++) design.pieces.get(i).color = Design.free(0x0A0000 * i);
        design.settle();
        assertEquals(0x0A0000 * 14, Design.rgb(design.pieces.get(14).color));
        assertEquals(0x0A0000 * 14, Design.rgb(design.pieces.get(15).color));
        assertArrayEquals(design.bytes(), Design.read(design.code()).bytes());
    }

    @Test
    public void repeatedShapesAreBalancedAndTheEraserErases() {
        Design design = new Design();
        Design.Piece piece = new Design.Piece(0);
        piece.move(0.2, 0.3);
        piece.resize(0.2, 0.2);
        piece.repeat = Design.LEFT_RIGHT;
        design.pieces.add(piece);
        int[] image = BodyPaint.design(design, 64, shape -> full());
        int inked = 0;
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            if (image[y * 64 + x] >>> 24 > 0) inked++;
            assertEquals(image[y * 64 + x] >>> 24, image[y * 64 + 63 - x] >>> 24, 2);
        }
        assertTrue(inked > 200);
        Design.Piece hole = new Design.Piece(2);
        hole.resize(2, 2);
        hole.color = Design.ERASER;
        design.pieces.add(hole);
        assertFalse(design.empty());
        for (int argb : BodyPaint.design(design, 64, shape -> full())) assertEquals(0, argb >>> 24);
    }

    /** The place clicked on a copy, brought back to the shape itself, is the one that is drawn there. */
    @Test
    public void everyCopyIsDrawnWhereItIsTaken() {
        for (int repeat = 0; repeat < Design.REPEATS; repeat++) {
            Design design = new Design();
            Design.Piece piece = new Design.Piece(0);
            piece.move(0.75, 0.5);
            piece.resize(0.12, 0.12);
            piece.repeat = repeat;
            design.pieces.add(piece);
            int[] image = BodyPaint.design(design, 128, shape -> full());
            for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                boolean in = false;
                for (Design.Copy copy : Design.copies(piece)) {
                    double px = (x + 0.5) / 128, py = (y + 0.5) / 128;
                    in |= Math.abs(copy.x(px, py) - piece.centerX()) < piece.width() / 2 && Math.abs(copy.y(px, py) - piece.centerY()) < piece.height() / 2;
                }
                assertEquals(in, image[y * 128 + x] >>> 24 > 0);
            }
        }
    }

    @Test
    public void surprisesAreNeverEmpty() {
        for (int seed = 0; seed < 300; seed++) {
            Design design = Surprise.make(new Random(seed));
            assertFalse(design.empty());
            for (Design.Piece piece : design.pieces) assertTrue(Shape.known(piece.shape));
            assertArrayEquals(design.bytes(), Design.read(design.code()).bytes());
        }
    }
}
