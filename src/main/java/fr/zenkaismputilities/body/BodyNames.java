package fr.zenkaismputilities.body;

import fr.zenkaismputilities.core.L;

/** Names shown to the player. */
final class BodyNames {
    private BodyNames() {}

    static String shape(int shape) {
        if (Shape.motif(shape) != null) return motif(Shape.motif(shape));
        if (shape >= Shape.SIMPLE) return String.valueOf((char) (shape < Shape.SIMPLE + 26 ? 'A' + shape - Shape.SIMPLE : '0' + shape - Shape.SIMPLE - 26));
        return switch (shape) {
            case 0 -> L.t("Disc");
            case 1 -> L.t("Ring");
            case 2 -> L.t("Square");
            case 3 -> L.t("Frame");
            case 4 -> L.t("Triangle");
            case 5 -> L.t("Hollow triangle");
            case 6 -> L.t("Diamond");
            case 7 -> L.t("Star");
            case 8 -> L.t("Sparkle");
            case 9 -> L.t("Heart");
            case 10 -> L.t("Drop");
            case 11 -> L.t("Moon");
            case 12 -> L.t("Lightning bolt");
            case 13 -> L.t("Flame");
            case 14 -> L.t("Blade");
            case 15 -> L.t("Stroke");
            case 16 -> L.t("Wave");
            case 17 -> L.t("Spiral");
            case 18 -> L.t("Horn");
            case 19 -> L.t("Eye");
            case 20 -> L.t("Wing");
            case 21 -> L.t("Crown");
            case 22 -> L.t("Paw");
            case 23 -> L.t("Ear");
            case 24 -> L.t("Sword");
            case 25 -> L.t("Arrow");
            case 26 -> L.t("Half disc");
            default -> L.t("Dots");
        };
    }

    static String weapon(int place) {
        return switch (place) {
            case WeaponPlace.LEFT_SHOULDER -> L.t("Back, left shoulder");
            case WeaponPlace.RIGHT_SHOULDER -> L.t("Back, right shoulder");
            case WeaponPlace.UPRIGHT -> L.t("Upright on the back");
            case WeaponPlace.WAIST -> L.t("Across the waist");
            case WeaponPlace.LEFT_HIP -> L.t("Belt, left");
            case WeaponPlace.RIGHT_HIP -> L.t("Belt, right");
            case WeaponPlace.HIDDEN -> L.t("Not shown");
            default -> L.t("Usual place");
        };
    }

    static String repeat(int repeat) {
        return switch (repeat) {
            case Design.LEFT_RIGHT -> L.t("Left and right");
            case Design.UP_DOWN -> L.t("Top and bottom");
            case Design.FOUR_SIDES -> L.t("Four sides");
            case Design.THREE -> L.t("3 around");
            case Design.FOUR -> L.t("4 around");
            case Design.SIX -> L.t("6 around");
            case Design.EIGHT -> L.t("8 around");
            default -> L.t("Off");
        };
    }

    static String motif(Motif motif) {
        return switch (motif) {
            case DRAWING -> L.t("My drawing");
            case CLAWS -> L.t("Three claws on the eye");
            case SLASH -> L.t("Cut on the eye");
            case CROSS -> L.t("Cross scar");
            case STITCHES -> L.t("Stitches");
            case GASH -> L.t("Great gash");
            case CRACKS -> L.t("Cracks");
            case DRAGON -> L.t("Dragon");
            case WINGS -> L.t("Wings");
            case TRIBAL_BACK -> L.t("Tribal back");
            case TRIBAL_CHEST -> L.t("Tribal chest");
            case SPINE -> L.t("Spine");
            case TRIBAL_SWIRL -> L.t("Tribal swirl");
            case SUN -> L.t("Sun");
            case MOON -> L.t("Moon");
            case LOTUS -> L.t("Lotus");
            case STAR_BALL -> L.t("Four-star ball");
            case FLAME -> L.t("Flame");
            case BOLT -> L.t("Lightning bolt");
            case SEAL -> L.t("Seal");
            case COMMAS -> L.t("Three commas");
            case BLOSSOM -> L.t("Cherry blossom");
            case SKULL -> L.t("Skull");
            case EYE -> L.t("Third eye");
            case TIGER -> L.t("Tiger stripes");
            case ARROW_MARKS -> L.t("Chevrons");
            case SLEEVE_DRAGON -> L.t("Dragon sleeve");
            case SLEEVE_SNAKE -> L.t("Snake sleeve");
            case SLEEVE_TRIBAL -> L.t("Tribal sleeve");
            case SLEEVE_FLAMES -> L.t("Flame sleeve");
            case SLEEVE_WAVES -> L.t("Wave sleeve");
            case BANDS -> L.t("Black bands");
            case THORN_BAND -> L.t("Thorn band");
            case RUNE_BAND -> L.t("Rune band");
            case CHAIN -> L.t("Chain");
            case CIRCUIT -> L.t("Circuit");
            case KANJI_POWER -> L.t("Kanji: power");
            case KANJI_HEAVEN -> L.t("Kanji: heaven");
            case KANJI_FIRE -> L.t("Kanji: fire");
            case KANJI_HEART -> L.t("Kanji: heart");
            case KANJI_KING -> L.t("Kanji: king");
            case KANJI_WARRIOR -> L.t("Kanji: warrior");
            case KANJI_GOD -> L.t("Kanji: god");
            case KANJI_DEMON -> L.t("Kanji: demon");
            case WHISKERS -> L.t("Whiskers");
            case WAR_PAINT -> L.t("War paint");
            case DIAMOND -> L.t("Forehead mark");
            case FANG_MARK -> L.t("Fangs under the eyes");
            case FACE_MARKS -> L.t("Curse marks");
        };
    }

    static String region(Motif.Region region) {
        return switch (region) {
            case HEAD -> L.t("Head");
            case TORSO -> L.t("Torso");
            case RIGHT_ARM -> L.t("Right arm");
            case LEFT_ARM -> L.t("Left arm");
            case RIGHT_LEG -> L.t("Right leg");
            case LEFT_LEG -> L.t("Left leg");
        };
    }

    static String beard(int beard) {
        return switch (beard) {
            case 1 -> L.t("Stubble");
            case 2 -> L.t("Goatee");
            case 3 -> L.t("Circle");
            case 4 -> L.t("Short");
            case 5 -> L.t("Long");
            case 6 -> L.t("Old master");
            case 7 -> L.t("Braid");
            case 8 -> L.t("Mutton chops");
            case 9 -> L.t("Pointed");
            case 10 -> L.t("Two points");
            case 11 -> L.t("Wild");
            case Beard.OWN -> L.t("My beard");
            default -> L.t("No beard");
        };
    }

    static String moustache(int moustache) {
        return switch (moustache) {
            case 1 -> L.t("Thin");
            case 2 -> L.t("Thick");
            case 3 -> L.t("Handlebar");
            case 4 -> L.t("Chevron");
            case 5 -> L.t("Horseshoe");
            case 6 -> L.t("Falling");
            case 7 -> L.t("Walrus");
            default -> L.t("No moustache");
        };
    }
}
