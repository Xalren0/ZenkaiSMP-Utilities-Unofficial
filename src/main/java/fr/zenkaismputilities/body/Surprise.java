package fr.zenkaismputilities.body;

import java.util.Random;

/** A design made by chance, always balanced: something in the middle, then one to three crowns or wings around it. */
final class Surprise {
    private Surprise() {}

    private static final int[] MIDDLE = {Shape.STAR, Shape.SPARKLE, Shape.HEART, Shape.CRESCENT, Shape.BOLT, Shape.FLAME, Shape.SWORD, Shape.DOT, 19, 17, 21,
            Shape.of(Motif.SKULL), Shape.of(Motif.EYE), Shape.of(Motif.DRAGON), Shape.of(Motif.SUN), Shape.of(Motif.STAR_BALL), Shape.of(Motif.KANJI_GOD),
            Shape.of(Motif.KANJI_POWER), Shape.of(Motif.LOTUS)};
    private static final int[] AROUND = {Shape.BLADE, Shape.HORN, Shape.DROP, Shape.FLAME, Shape.CRESCENT, Shape.SPARKLE, Shape.BOLT, 6, 4, 16, 20, 27};
    private static final int[] REPEATS = {Design.LEFT_RIGHT, Design.LEFT_RIGHT, Design.LEFT_RIGHT, Design.THREE, Design.FOUR, Design.SIX, Design.EIGHT};
    /** Two inks that go together: black first, for most of it. */
    private static final int[][] INKS = {{0, 0}, {0, 5}, {0, 1}, {4, 5}, {0, 7}, {10, 9}, {0, 11}, {5, 7}, {0, 12}, {0, 9}};

    static Design make(Random random) {
        Design design = new Design();
        int[] inks = INKS[random.nextInt(INKS.length)];
        int repeat = REPEATS[random.nextInt(REPEATS.length)], crowns = 1 + random.nextInt(3);
        for (int i = crowns; i >= 1; i--) {
            Design.Piece piece = new Design.Piece(AROUND[random.nextInt(AROUND.length)]);
            double far = 0.12 + 0.11 * i + random.nextDouble() * 0.05, angle = repeat == Design.LEFT_RIGHT ? (random.nextDouble() - 0.5) * 2.4
                    : random.nextDouble() * 2 * Math.PI;
            piece.move(0.5 + Math.cos(angle) * far, 0.5 + Math.sin(angle) * far);
            double size = 0.2 + random.nextDouble() * 0.28;
            piece.resize(size, size * (0.6 + random.nextDouble() * 0.6));
            // Along the way out, or across it.
            piece.turn(angle + (random.nextInt(3) == 0 ? Math.PI / 2 : 0));
            piece.repeat = repeat;
            piece.color = inks[i % 2];
            design.pieces.add(piece);
        }
        if (repeat != Design.LEFT_RIGHT && random.nextBoolean()) {
            Design.Piece ring = new Design.Piece(Shape.RING);
            double size = 0.3 + random.nextDouble() * 0.5;
            ring.resize(size, size);
            ring.color = inks[0];
            design.pieces.add(ring);
        }
        Design.Piece middle = new Design.Piece(MIDDLE[random.nextInt(MIDDLE.length)]);
        double size = 0.3 + random.nextDouble() * 0.2;
        middle.resize(size, size);
        middle.color = inks[1];
        design.pieces.add(middle);
        return design;
    }
}
