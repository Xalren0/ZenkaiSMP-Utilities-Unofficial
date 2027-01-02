package fr.zenkaismputilities.body;

/**
 * Movement of a beard: one weight hanging from the chin, which the locks follow more or less. It falls straight down when the head leans,
 * swings when the player turns, runs or stops, and never goes behind the place of a still beard: nothing enters the face or the chest.
 */
final class Sway {
    /** Blocks between the chin and the weight; pull towards its place, brake, and air. */
    private static final double LONG = 0.3, PULL = 120, BRAKE = 9, AIR = 2;
    /** Share of the real weight: the rest keeps the shape of the beard. Sine of the widest angle. */
    private static final double HANG = 0.85, WIDEST = 0.85;
    /** Locks that move a little apart, each on the front of the face, on its right and on its left. */
    static final int PHASES = 4, GROUPS = PHASES * 3;

    private final double[] at = new double[3], speed = new double[3], root = new double[3], pace = new double[3];
    private boolean placed;
    /** To the side, up and forward (negative), for a lock one block long. */
    final float[] lean = new float[3];

    /**
     * x, y, z: chin in the world. axes: directions of the head in the world, side, up and back, three numbers each.
     */
    void step(double x, double y, double z, double[] axes, double seconds) {
        double[] now = {x, y, z}, aim = new double[3];
        double far = 0, size = 0;
        for (int i = 0; i < 3; i++) {
            far += (now[i] - root[i]) * (now[i] - root[i]);
            aim[i] = -axes[3 + i] * (1 - HANG) - (i == 1 ? HANG : 0);
            size += aim[i] * aim[i];
        }
        size = Math.sqrt(size);
        if (size < 1e-3) for (int i = 0; i < 3; i++) aim[i] = -axes[3 + i];
        else for (int i = 0; i < 3; i++) aim[i] /= size;
        if (!placed || seconds > 1 || far > 36) {
            for (int i = 0; i < 3; i++) {
                at[i] = aim[i] * LONG;
                speed[i] = pace[i] = 0;
            }
            placed = true;
        } else if (seconds > 0) {
            double soft = 1 - Math.exp(-12 * seconds);
            for (int i = 0; i < 3; i++) {
                double change = ((now[i] - root[i]) / seconds - pace[i]) * soft;
                pace[i] += change;
                speed[i] -= change;
            }
            int steps = (int) Math.max(1, Math.min(8, Math.ceil(seconds * 60)));
            double time = Math.min(seconds, 0.2) / steps;
            for (int n = 0; n < steps; n++) move(aim, time);
        }
        System.arraycopy(now, 0, root, 0, 3);
        lean(axes, aim);
    }

    private void move(double[] aim, double time) {
        double size = 0, along = 0;
        for (int i = 0; i < 3; i++) {
            speed[i] += (PULL * (aim[i] * LONG - at[i]) - BRAKE * speed[i] - AIR * pace[i]) * time;
            at[i] += speed[i] * time;
            size += at[i] * at[i];
        }
        size = Math.sqrt(size);
        for (int i = 0; i < 3; i++) {
            at[i] = size < 1e-6 ? aim[i] * LONG : at[i] * LONG / size;
            along += speed[i] * at[i] / LONG;
        }
        for (int i = 0; i < 3; i++) speed[i] -= along * at[i] / LONG;
    }

    private void lean(double[] axes, double[] aim) {
        double side = 0, back = 0, still = 0;
        for (int i = 0; i < 3; i++) {
            side += axes[i] * at[i] / LONG;
            back += axes[6 + i] * at[i] / LONG;
            still += axes[6 + i] * aim[i];
        }
        back = Math.min(back, Math.min(0, still));
        double wide = Math.sqrt(side * side + back * back);
        if (wide > WIDEST) {
            side *= WIDEST / wide;
            back *= WIDEST / wide;
            wide = WIDEST;
        }
        lean[0] = (float) side;
        lean[1] = (float) (1 - Math.sqrt(1 - wide * wide));
        lean[2] = (float) back;
    }

    /** One movement for each group of locks. share: from 0, still, to 1. wild: the ki blows. */
    static void groups(float[] lean, double time, boolean wild, float share, float[] out) {
        double wind = wild ? 0.17 : 0.045, pace = wild ? 5 : 1.2;
        for (int i = 0; i < GROUPS; i++) {
            int phase = i % PHASES, face = i / PHASES;
            double side = lean[0] + Math.sin(time * pace + phase * 1.7) * wind;
            // On a cheek: away from it, never inside.
            if (face == 1) side = Math.max(0, side);
            if (face == 2) side = Math.min(0, side);
            out[i * 3] = (float) side * share;
            out[i * 3 + 1] = (lean[1] + (wild ? 0.14f : 0)) * share;
            out[i * 3 + 2] = (float) (lean[2] - (0.5 + 0.5 * Math.sin(time * pace * 0.8 + phase * 2.3)) * wind) * share;
        }
    }

    /** How much a point moves, in blocks: barely near the skin, more and more along a long lock. along: pixels from the skin. */
    static float weight(double along) {
        return along <= 0 ? 0 : (float) (along / 16 * Math.min(1, along / 5));
    }
}
