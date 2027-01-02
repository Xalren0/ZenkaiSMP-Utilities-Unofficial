package fr.zenkaismputilities.body;

import fr.zenkaismputilities.core.L;

/** Names shown to the player. */
final class BodyNames {
    private BodyNames() {}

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
