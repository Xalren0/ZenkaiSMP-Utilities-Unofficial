package fr.zenkaismputilities.body;

/**
 * Shapes of the tattoo creator, one image for all of them (outils/Motifs.java), then the drawings of Motif. The number of a shape is sent
 * to the other players: none is ever moved.
 */
final class Shape {
    private Shape() {}

    /** Cells of the image, each side of it, and pixels of a cell. */
    static final int COUNT = 64, GRID = 8, CELL = 96;
    static final int SIMPLE = 28, LETTERS = 36;
    private static final int DRAWINGS = 64;
    /** Those that the surprise uses. */
    static final int STAR = 7, SPARKLE = 8, HEART = 9, DROP = 10, CRESCENT = 11, BOLT = 12, FLAME = 13, BLADE = 14, HORN = 18, SWORD = 24, DOT = 0,
            RING = 1;

    static int of(Motif motif) {
        return DRAWINGS + motif.ordinal();
    }

    /** The drawing of this number; null for a shape, or for one that this version does not have. */
    static Motif motif(int shape) {
        Motif motif = shape < DRAWINGS ? null : Motif.of(shape - DRAWINGS);
        return motif == Motif.DRAWING || motif != null && motif.kind == Motif.Kind.SLEEVE ? null : motif;
    }

    static boolean known(int shape) {
        return shape >= 0 && shape < COUNT || motif(shape) != null;
    }
}
