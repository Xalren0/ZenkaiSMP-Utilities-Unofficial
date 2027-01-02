package fr.zenkaismputilities.body;

/**
 * Drawings of the mod, all our own (outils/Motifs.java). The order is the number sent to the other players: a new one goes at the end,
 * and none is ever moved or removed.
 */
enum Motif {
    DRAWING(Kind.TATTOO, Region.TORSO, 213, 20, 8),
    CLAWS(Kind.SCAR, Region.HEAD, 112, 32, 7),
    SLASH(Kind.SCAR, Region.HEAD, 112, 32, 7),
    CROSS(Kind.SCAR, Region.TORSO, 85, 24, 8),
    STITCHES(Kind.SCAR, Region.HEAD, 112, 42, 5),
    GASH(Kind.SCAR, Region.TORSO, 85, 27, 11),
    CRACKS(Kind.TATTOO, Region.TORSO, 85, 26, 10),
    DRAGON(Kind.TATTOO, Region.TORSO, 213, 30, 10),
    WINGS(Kind.TATTOO, Region.TORSO, 213, 27, 10),
    TRIBAL_BACK(Kind.TATTOO, Region.TORSO, 213, 29, 9),
    TRIBAL_CHEST(Kind.TATTOO, Region.TORSO, 85, 24, 9),
    SPINE(Kind.TATTOO, Region.TORSO, 213, 31, 11),
    TRIBAL_SWIRL(Kind.TATTOO, Region.RIGHT_ARM, 32, 18, 5),
    SUN(Kind.TATTOO, Region.TORSO, 213, 20, 7),
    MOON(Kind.TATTOO, Region.TORSO, 213, 20, 7),
    LOTUS(Kind.TATTOO, Region.TORSO, 213, 20, 7),
    STAR_BALL(Kind.TATTOO, Region.RIGHT_ARM, 32, 15, 4),
    FLAME(Kind.TATTOO, Region.RIGHT_ARM, 32, 18, 4),
    BOLT(Kind.TATTOO, Region.RIGHT_ARM, 32, 18, 4),
    SEAL(Kind.TATTOO, Region.TORSO, 213, 22, 8),
    COMMAS(Kind.TATTOO, Region.RIGHT_ARM, 32, 15, 3),
    BLOSSOM(Kind.TATTOO, Region.TORSO, 213, 25, 9),
    SKULL(Kind.TATTOO, Region.RIGHT_ARM, 32, 17, 4),
    EYE(Kind.TATTOO, Region.TORSO, 85, 16, 6),
    TIGER(Kind.TATTOO, Region.TORSO, 85, 30, 10),
    ARROW_MARKS(Kind.TATTOO, Region.TORSO, 213, 26, 9),
    SLEEVE_DRAGON(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    SLEEVE_SNAKE(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    SLEEVE_TRIBAL(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    SLEEVE_FLAMES(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    SLEEVE_WAVES(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    BANDS(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    THORN_BAND(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    RUNE_BAND(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    CHAIN(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    CIRCUIT(Kind.SLEEVE, Region.RIGHT_ARM, 128, 32, 8),
    KANJI_POWER(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    KANJI_HEAVEN(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    KANJI_FIRE(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    KANJI_HEART(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    KANJI_KING(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    KANJI_WARRIOR(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    KANJI_GOD(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    KANJI_DEMON(Kind.TATTOO, Region.TORSO, 213, 24, 8),
    WHISKERS(Kind.FACE, Region.HEAD, 76, 41, 3),
    WAR_PAINT(Kind.FACE, Region.HEAD, 78, 41, 3),
    DIAMOND(Kind.FACE, Region.HEAD, 96, 18, 2),
    FANG_MARK(Kind.FACE, Region.HEAD, 78, 43, 3),
    FACE_MARKS(Kind.FACE, Region.HEAD, 96, 32, 10);

    enum Kind {TATTOO, SCAR, SLEEVE, FACE}

    /** Parts of the body, each seen as a strip that goes around it: right side, front, left side, back. */
    enum Region {
        HEAD(32, 8), TORSO(24, 12), RIGHT_ARM(16, 12), LEFT_ARM(16, 12), RIGHT_LEG(16, 12), LEFT_LEG(16, 12);

        final int around, tall;

        Region(int around, int tall) {
            this.around = around;
            this.tall = tall;
        }

        Region other() {
            return switch (this) {
                case RIGHT_ARM -> LEFT_ARM;
                case LEFT_ARM -> RIGHT_ARM;
                case RIGHT_LEG -> LEFT_LEG;
                case LEFT_LEG -> RIGHT_LEG;
                default -> this;
            };
        }

        boolean limb() {
            return this != HEAD && this != TORSO;
        }
    }

    private static final Motif[] ALL = values();
    static final int COUNT = ALL.length;

    final Kind kind;
    final Region region;
    /** Place given to it at first: around from 0 to 255, height from 0 to 63, size from 0 to 15. */
    final int turn, height, size;

    Motif(Kind kind, Region region, int turn, int height, int size) {
        this.kind = kind;
        this.region = region;
        this.turn = turn;
        this.height = height;
        this.size = size;
    }

    /** Null for a drawing of a later version. */
    static Motif of(int number) {
        return number >= 0 && number < ALL.length ? ALL[number] : null;
    }

    String file() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
