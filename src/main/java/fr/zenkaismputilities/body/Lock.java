package fr.zenkaismputilities.body;

import java.util.ArrayList;
import java.util.List;

/**
 * One lock of a beard, like a strand of the hair editor: where it is planted, where it goes, and its size. Kept as the whole numbers that
 * are sent to the other players, so that everyone sees exactly the same beard.
 */
final class Lock {
    /** As many as one message can carry. */
    static final int MOST = 24, BYTES = 9;

    /** What can be set on a lock: number of bits, value of 0, and step. Places are in pixels of the head, angles in degrees. */
    enum Field {
        /** To the left of the character, up from the neck, and behind the face (-4). */
        X(8, -5.333, 1 / 24.0), Y(8, -5, 1 / 22.0), Z(8, -6, 1 / 40.0),
        /** From straight down: to the side, and away from the face; then how much each one turns along the lock. */
        SIDE(7, -180, 360 / 128.0), TURN(6, -128, 4), OUT(6, -32, 2), CURL(6, -64, 2),
        WIDE(5, 0.2, 0.1), DEEP(4, 0.2, 0.1), TALL(6, 0.3, 0.14), END(4, 0.1, 0.12), BOTH(1, 0, 1);

        final int bits;
        final double zero, step;

        Field(int bits, double zero, double step) {
            this.bits = bits;
            this.zero = zero;
            this.step = step;
        }

        int most() {
            return (1 << bits) - 1;
        }
    }

    private static final Field[] FIELDS = Field.values();
    private final int[] values = new int[FIELDS.length];

    double get(Field field) {
        return field.zero + values[field.ordinal()] * field.step;
    }

    Lock set(Field field, double value) {
        long number = Math.round((value - field.zero) / field.step);
        values[field.ordinal()] = (int) Math.max(0, Math.min(field.most(), number));
        return this;
    }

    /** The same lock on the other half of the face. */
    boolean both() {
        return values[Field.BOTH.ordinal()] != 0;
    }

    Lock copy() {
        Lock copy = new Lock();
        System.arraycopy(values, 0, copy.values, 0, values.length);
        return copy;
    }

    // ------------------------------------------------------------------ place on the face

    /** Way along the face, from the chin (0) to the ear (8); negative on the other half. */
    double around() {
        double x = get(Field.X), z = get(Field.Z), from = Math.abs(x);
        boolean side = from > 3.7 && z > -3.9;
        return (x < 0 ? -1 : 1) * (side ? 8 + Math.min(0, z) : Math.min(4, from));
    }

    /** How far from the skin; negative inside. */
    double away() {
        double x = Math.abs(get(Field.X)), z = get(Field.Z);
        return x > 3.7 && z > -3.9 ? x - 4 : -4 - z;
    }

    void place(double around, double away) {
        double from = Math.min(8, Math.abs(around)), half = around < 0 ? -1 : 1;
        set(Field.X, half * (from <= 4 ? from : 4 + away));
        set(Field.Z, from <= 4 ? -4 - away : from - 8);
    }

    // ------------------------------------------------------------------ in bytes

    static byte[] write(List<Lock> locks) {
        byte[] out = new byte[locks.size() * BYTES];
        for (int i = 0; i < locks.size(); i++) {
            int bit = i * BYTES * 8;
            for (Field field : FIELDS) for (int k = field.bits - 1; k >= 0; k--, bit++)
                out[bit >> 3] |= (byte) ((locks.get(i).values[field.ordinal()] >> k & 1) << 7 - (bit & 7));
        }
        return out;
    }

    /** Null when these bytes are not locks. Any value of a field is within its bounds. */
    static List<Lock> read(byte[] in) {
        if (in == null || in.length % BYTES != 0 || in.length > MOST * BYTES) return null;
        List<Lock> locks = new ArrayList<>();
        for (int i = 0; i < in.length / BYTES; i++) {
            Lock lock = new Lock();
            int bit = i * BYTES * 8;
            for (Field field : FIELDS) for (int k = 0; k < field.bits; k++, bit++)
                lock.values[field.ordinal()] = lock.values[field.ordinal()] << 1 | in[bit >> 3] >> 7 - (bit & 7) & 1;
            locks.add(lock);
        }
        return locks;
    }
}
