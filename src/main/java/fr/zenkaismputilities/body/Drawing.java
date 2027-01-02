package fr.zenkaismputilities.body;

import java.util.Arrays;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * The player's own tattoo: 32 x 32 points, inked or not. Nothing else can be sent to another player, neither an image nor a file, so
 * its size and its content are known in advance.
 */
final class Drawing {
    private Drawing() {}

    static final int SIDE = 32, BYTES = SIDE * SIDE / 8;
    /** Most bytes sent: a first one for the way they are written. */
    static final int MOST = BYTES + 1;

    static boolean get(byte[] points, int x, int y) {
        int i = y * SIDE + x;
        return (points[i >> 3] >> (i & 7) & 1) != 0;
    }

    static void set(byte[] points, int x, int y, boolean on) {
        if (x < 0 || y < 0 || x >= SIDE || y >= SIDE) return;
        int i = y * SIDE + x;
        if (on) points[i >> 3] |= (byte) (1 << (i & 7));
        else points[i >> 3] &= (byte) ~(1 << (i & 7));
    }

    static boolean empty(byte[] points) {
        if (points != null) for (byte b : points) if (b != 0) return false;
        return true;
    }

    static byte[] pack(byte[] points) {
        Deflater zip = new Deflater(9, true);
        zip.setInput(points);
        zip.finish();
        byte[] small = new byte[MOST];
        int length = zip.deflate(small, 1, BYTES);
        boolean done = zip.finished();
        zip.end();
        if (done && length < BYTES) {
            small[0] = 1;
            return Arrays.copyOf(small, length + 1);
        }
        small[0] = 0;
        System.arraycopy(points, 0, small, 1, BYTES);
        return small;
    }

    /** Null for anything but a drawing of the right size. */
    static byte[] unpack(byte[] in) {
        if (in == null || in.length < 2 || in.length > MOST) return null;
        if (in[0] == 0) return in.length == MOST ? Arrays.copyOfRange(in, 1, MOST) : null;
        if (in[0] != 1) return null;
        Inflater zip = new Inflater(true);
        try {
            zip.setInput(in, 1, in.length - 1);
            // One byte more: a longer content is refused instead of being cut.
            byte[] out = new byte[BYTES + 1];
            int length = 0, read;
            while (length <= BYTES && (read = zip.inflate(out, length, out.length - length)) > 0) length += read;
            return length == BYTES ? Arrays.copyOf(out, BYTES) : null;
        } catch (DataFormatException e) {
            return null;
        } finally {
            zip.end();
        }
    }

    /**
     * An image of any size becomes points: what is opaque and darker than the average. A white drawing on nothing counts as ink. argb: w x h.
     */
    static byte[] from(int[] argb, int w, int h) {
        byte[] points = new byte[BYTES];
        int side = Math.max(w, h);
        double[] cover = new double[SIDE * SIDE], dark = new double[SIDE * SIDE];
        double clear = 0, sum = 0, low = 255, high = 0;
        for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) {
            int x0 = x * side / SIDE - (side - w) / 2, y0 = y * side / SIDE - (side - h) / 2, n = 0;
            int x1 = Math.max(x0 + 1, (x + 1) * side / SIDE - (side - w) / 2), y1 = Math.max(y0 + 1, (y + 1) * side / SIDE - (side - h) / 2);
            double a = 0, l = 0;
            for (int j = y0; j < y1; j++) for (int i = x0; i < x1; i++) {
                n++;
                if (i < 0 || j < 0 || i >= w || j >= h) continue;
                int p = argb[j * w + i], pa = p >>> 24;
                a += pa / 255.0;
                l += pa / 255.0 * ((p >> 16 & 255) * 0.3 + (p >> 8 & 255) * 0.59 + (p & 255) * 0.11);
            }
            int at = y * SIDE + x;
            cover[at] = a / n;
            dark[at] = a == 0 ? 255 : l / a;
            if (cover[at] < 0.5) clear++;
            else {
                sum += dark[at];
                low = Math.min(low, dark[at]);
                high = Math.max(high, dark[at]);
            }
        }
        double solid = SIDE * SIDE - clear, middle = solid == 0 ? 0 : sum / solid;
        // With a transparent background, the drawing is everything that is not transparent, unless it has a light inside.
        boolean flat = clear > SIDE && high - low < 90;
        for (int i = 0; i < cover.length; i++) if (cover[i] >= 0.5 && (flat || dark[i] < middle))
            set(points, i % SIDE, i / SIDE, true);
        return points;
    }
}
