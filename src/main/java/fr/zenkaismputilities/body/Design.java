package fr.zenkaismputilities.body;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A tattoo made by the player: shapes laid on one another, each with its place, its size, its angle and its color. Nothing else can be
 * sent to another player, neither an image nor a file: a design is only a list of the shapes of the mod.
 */
public final class Design {
    /** Shapes in one design, designs of one player, and bytes of one shape and of one color. */
    static final int MOST = 64, SLOTS = 16, BYTES = 6, RGB = 3;
    /** Number of a worn design in BodyLook.Layer: this one, plus its slot. The 3.1 draws nothing for these numbers. */
    static final int FIRST = 240;
    /** Color of a shape: the number of an ink, the eraser, or FREE with any color. */
    static final int COLORS = 16, ERASER = 16, FREE = 1 << 24;
    /** Colors of their own in one design: they are sent once, and the shapes only say which one they have. */
    static final int OWN = 15;
    /** Around the middle of the design. */
    static final int ALONE = 0, LEFT_RIGHT = 1, UP_DOWN = 2, FOUR_SIDES = 3, THREE = 4, FOUR = 5, SIX = 6, EIGHT = 7, REPEATS = 8;
    static final int PLACES = 127, SIZES = 31, ANGLES = 64;
    private static final String CODE = "ZTAT2-";

    /** One shape. Its fields are whole numbers within their bounds: what is drawn is what is sent. */
    static final class Piece {
        int shape, x = PLACES / 2 + 1, y = PLACES / 2 + 1, wide = 21, tall = 21, angle, color, repeat;
        boolean flip;

        Piece(int shape) {
            this.shape = shape;
        }

        Piece copy() {
            Piece copy = new Piece(shape);
            copy.x = x;
            copy.y = y;
            copy.wide = wide;
            copy.tall = tall;
            copy.angle = angle;
            copy.color = color;
            copy.repeat = repeat;
            copy.flip = flip;
            return copy;
        }

        /** In parts of the side of the design. A little room is left outside of it. */
        double centerX() {
            return place(x);
        }

        double centerY() {
            return place(y);
        }

        double width() {
            return size(wide);
        }

        double height() {
            return size(tall);
        }

        double turn() {
            return angle * 2 * Math.PI / ANGLES;
        }

        void move(double toX, double toY) {
            x = at(toX);
            y = at(toY);
        }

        void resize(double width, double height) {
            wide = step(width);
            tall = step(height);
        }

        void grow(int steps) {
            wide = Math.max(0, Math.min(SIZES, wide + steps));
            tall = Math.max(0, Math.min(SIZES, tall + steps));
        }

        void turn(double radians) {
            angle = Math.floorMod(Math.round(radians * ANGLES / 2 / Math.PI), ANGLES);
        }

        private static double place(int value) {
            return (value - 64) / 104.0 + 0.5;
        }

        private static int at(double place) {
            return (int) Math.max(0, Math.min(PLACES, Math.round((place - 0.5) * 104) + 64));
        }

        private static double size(int value) {
            return 0.05 * Math.pow(1.107, value);
        }

        private static int step(double size) {
            return (int) Math.max(0, Math.min(SIZES, Math.round(Math.log(Math.max(size, 0.001) / 0.05) / Math.log(1.107))));
        }

        /** own: colors of the design that are not inks. */
        private long bits(List<Integer> own) {
            long bits = shape;
            bits = bits << 7 | x;
            bits = bits << 7 | y;
            bits = bits << 5 | wide;
            bits = bits << 5 | tall;
            bits = bits << 6 | angle;
            bits = bits << 5 | (color >= FREE ? ERASER + 1 + own.indexOf(color) : color);
            bits = bits << 3 | repeat;
            return (bits << 1 | (flip ? 1 : 0)) << 2;
        }

        private static Piece of(long bits, int[] own) {
            Piece piece = new Piece((int) (bits >> 41) & 127);
            piece.x = (int) (bits >> 34) & 127;
            piece.y = (int) (bits >> 27) & 127;
            piece.wide = (int) (bits >> 22) & 31;
            piece.tall = (int) (bits >> 17) & 31;
            piece.angle = (int) (bits >> 11) & 63;
            int color = (int) (bits >> 6) & 31;
            piece.color = color <= ERASER ? color : color - ERASER <= own.length ? own[color - ERASER - 1] : 0;
            piece.repeat = (int) (bits >> 3) & 7;
            piece.flip = (bits >> 2 & 1) != 0;
            return piece;
        }
    }

    /** One of the places where a repeated shape is drawn: from the design to where the shape itself was put. */
    record Copy(double xx, double xy, double yx, double yy) {
        double x(double x, double y) {
            return (x - 0.5) * xx + (y - 0.5) * xy + 0.5;
        }

        double y(double x, double y) {
            return (x - 0.5) * yx + (y - 0.5) * yy + 0.5;
        }
    }

    private static final Copy[][] REPEATED = new Copy[REPEATS][];

    static {
        Copy same = new Copy(1, 0, 0, 1), left = new Copy(-1, 0, 0, 1), up = new Copy(1, 0, 0, -1), back = new Copy(-1, 0, 0, -1);
        REPEATED[ALONE] = new Copy[]{same};
        REPEATED[LEFT_RIGHT] = new Copy[]{left, same};
        REPEATED[UP_DOWN] = new Copy[]{up, same};
        REPEATED[FOUR_SIDES] = new Copy[]{back, up, left, same};
        int[] turns = {3, 4, 6, 8};
        for (int i = 0; i < turns.length; i++) {
            Copy[] copies = new Copy[turns[i]];
            for (int k = 0; k < copies.length; k++) {
                // The one that was put comes last: it is the first one under the mouse.
                double angle = 2 * Math.PI * (k + 1) / copies.length, cos = Math.cos(angle), sin = Math.sin(angle);
                copies[k] = k == copies.length - 1 ? same : new Copy(cos, sin, -sin, cos);
            }
            REPEATED[THREE + i] = copies;
        }
    }

    static Copy[] copies(Piece piece) {
        return REPEATED[piece.repeat];
    }

    final List<Piece> pieces = new ArrayList<>();

    Design copy() {
        Design copy = new Design();
        for (Piece piece : pieces) copy.pieces.add(piece.copy());
        return copy;
    }

    boolean empty() {
        for (Piece piece : pieces) if (piece.color != ERASER) return false;
        return true;
    }

    static int free(int rgb) {
        return FREE | rgb & 0xFFFFFF;
    }

    static int rgb(int color) {
        return color >= FREE ? color & 0xFFFFFF : BodyPaint.COLORS[color];
    }

    private List<Integer> own() {
        List<Integer> own = new ArrayList<>();
        for (Piece piece : pieces) if (piece.color >= FREE && !own.contains(piece.color)) own.add(piece.color);
        return own;
    }

    /** Beyond the colors that can be sent, a shape takes the nearest of the others: what is seen here is what the other players see. */
    Design settle() {
        while (pieces.size() > MOST) pieces.remove(pieces.size() - 1);
        List<Integer> own = own();
        if (own.size() <= OWN) return this;
        List<Integer> kept = new ArrayList<>(own.subList(0, OWN));
        for (int i = 0; i < COLORS; i++) kept.add(i);
        for (Piece piece : pieces) if (piece.color >= FREE && !kept.contains(piece.color)) {
            int color = rgb(piece.color);
            piece.color = java.util.Collections.min(kept, java.util.Comparator.comparingInt(other -> apart(color, rgb(other))));
        }
        return this;
    }

    private static int apart(int a, int b) {
        int red = (a >> 16 & 255) - (b >> 16 & 255), green = (a >> 8 & 255) - (b >> 8 & 255), blue = (a & 255) - (b & 255);
        return 3 * red * red + 6 * green * green + blue * blue;
    }

    static boolean is(int motif) {
        return motif >= FIRST && motif < FIRST + SLOTS;
    }

    // ------------------------------------------------------------------ in bytes

    /** The number of colors of its own, these colors, then the shapes. */
    byte[] bytes() {
        settle();
        List<Integer> own = own();
        int at = 1 + own.size() * RGB;
        byte[] out = new byte[at + pieces.size() * BYTES];
        out[0] = (byte) own.size();
        for (int i = 0; i < own.size(); i++) put(out, 1 + i * RGB, RGB, own.get(i));
        for (int i = 0; i < pieces.size(); i++) put(out, at + i * BYTES, BYTES, pieces.get(i).bits(own));
        return out;
    }

    private static void put(byte[] out, int at, int bytes, long value) {
        for (int i = 0; i < bytes; i++) out[at + i] = (byte) (value >> 8 * (bytes - 1 - i));
    }

    private static long get(byte[] in, int at, int bytes) {
        long value = 0;
        for (int i = 0; i < bytes; i++) value = value << 8 | in[at + i] & 255;
        return value;
    }

    /** from: first color. */
    private static Design read(byte[] in, int from, int colors, int count) {
        Design design = new Design();
        int[] own = new int[colors];
        for (int i = 0; i < colors; i++) own[i] = free((int) get(in, from + i * RGB, RGB));
        for (int i = 0; i < count; i++) design.pieces.add(Piece.of(get(in, from + colors * RGB + i * BYTES, BYTES), own));
        return design;
    }

    /** Several designs: slot and number of colors, number of shapes, colors, shapes. */
    static byte[] write(Map<Integer, Design> designs) {
        byte[] out = new byte[0];
        for (Map.Entry<Integer, Design> entry : designs.entrySet()) {
            byte[] one = entry.getValue().bytes();
            int at = out.length;
            out = Arrays.copyOf(out, at + 1 + one.length);
            out[at] = (byte) (one[0] << 4 | entry.getKey());
            out[at + 1] = (byte) entry.getValue().pieces.size();
            System.arraycopy(one, 1, out, at + 2, one.length - 1);
        }
        return out;
    }

    /** Null when these bytes are not designs. */
    static Map<Integer, Design> read(byte[] in) {
        if (in == null) return null;
        Map<Integer, Design> out = new TreeMap<>();
        for (int at = 0; at < in.length; ) {
            if (at + 2 > in.length) return null;
            int slot = in[at] & 15, colors = (in[at] & 255) >> 4, count = in[at + 1], length = colors * RGB + count * BYTES;
            at += 2;
            if (count < 1 || count > MOST || at + length > in.length) return null;
            out.put(slot, read(in, at, colors, count));
            at += length;
        }
        return out;
    }

    /** First byte of a message: the last part, or another one follows. The 3.1 refuses both. */
    private static final byte END = 2, MORE = 3;

    private static byte check(byte[] bytes) {
        return (byte) Arrays.hashCode(bytes);
    }

    /** The designs of a look as one or two messages of at most this length; those that do not fit are left out. Null: nothing. */
    static byte[][] mail(Map<Integer, Design> worn, int most) {
        byte[] all = new byte[0];
        Map<Integer, Design> sent = new TreeMap<>();
        for (Map.Entry<Integer, Design> entry : worn.entrySet()) {
            sent.put(entry.getKey(), entry.getValue());
            byte[] longer = write(sent);
            if (longer.length <= 2 * (most - 2)) all = longer;
            else sent.remove(entry.getKey());
        }
        if (all.length == 0) return new byte[2][];
        byte check = check(all);
        int cut = Math.min(all.length, most - 2);
        return new byte[][]{part(cut < all.length ? MORE : END, check, all, 0, cut), cut < all.length ? part(END, check, all, cut, all.length) : null};
    }

    /** False when some of these designs are left out of the messages. */
    static boolean fits(Map<Integer, Design> worn, int most) {
        return write(worn).length <= 2 * (most - 2);
    }

    /** Where the weapon is goes with the second part, which the 3.1 does not read. */
    static byte[] with(byte[] second, int weapon) {
        byte[] out = second == null ? new byte[]{END, 0} : second.clone();
        out[0] |= (byte) (weapon << 4);
        return out;
    }

    static int weapon(byte[] second) {
        return second == null || second.length < 2 ? 0 : (second[0] & 255) >> 4;
    }

    private static byte[] part(byte kind, byte check, byte[] all, int from, int to) {
        byte[] part = new byte[to - from + 2];
        part[0] = kind;
        part[1] = check;
        System.arraycopy(all, from, part, 2, to - from);
        return part;
    }

    /** Null as long as the two parts do not belong together. */
    static Map<Integer, Design> read(byte[] first, byte[] second) {
        if (first == null || first.length < 2 || first[0] != END && first[0] != MORE) return null;
        byte[] all = Arrays.copyOfRange(first, 2, first.length);
        if (first[0] == MORE) {
            if (second == null || second.length < 2 || (second[0] & 15) != END || second[1] != first[1]) return null;
            int at = all.length;
            all = Arrays.copyOf(all, at + second.length - 2);
            System.arraycopy(second, 2, all, at, second.length - 2);
        }
        return check(all) == first[1] ? read(all) : null;
    }

    // ------------------------------------------------------------------ as a text to share

    String code() {
        byte[] bytes = bytes(), whole = Arrays.copyOf(bytes, bytes.length + 1);
        whole[bytes.length] = check(bytes);
        return CODE + Base64.getUrlEncoder().withoutPadding().encodeToString(whole);
    }

    /** Null for anything else than a code, whatever surrounds it. */
    static Design read(String text) {
        int from = text == null ? -1 : text.indexOf(CODE);
        if (from < 0) return null;
        int to = from += CODE.length();
        while (to < text.length() && (Character.isLetterOrDigit(text.charAt(to)) || text.charAt(to) == '-' || text.charAt(to) == '_')) to++;
        try {
            byte[] whole = Base64.getUrlDecoder().decode(text.substring(from, to));
            int length = whole.length - 1, colors = length < 1 ? 0 : whole[0], shapes = length - 1 - colors * RGB;
            if (colors < 0 || colors > OWN || shapes < BYTES || shapes % BYTES != 0 || shapes > MOST * BYTES) return null;
            return check(Arrays.copyOf(whole, length)) == whole[length] ? read(whole, 1, colors, shapes / BYTES) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
