package fr.zenkaismputilities.body;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** What a player wears on their skin: tattoos and scars, beard, moustache. Kept in the settings, and sent in a few bytes. */
public final class BodyLook {
    public static final int LAYERS = 8;
    static final int HEAD = 8, LAYER = 7;
    /** Colour that follows the hair, or the one of the drawing. */
    static final int AUTO = -1;
    /** Percent: far enough to be seen, not enough to cheat. */
    static final int SMALL = 75, LARGE = 125;

    /** One drawing on the skin. The fields are bounded by clean(). */
    public static final class Layer {
        public int motif, region, turn, height, size, angle, ink = 15, color = AUTO;
        public boolean flip, both;

        public Layer() {}

        Layer(Motif motif) {
            this.motif = motif.ordinal();
            region = motif.region.ordinal();
            turn = motif.turn;
            height = motif.height;
            size = motif.size;
            both = motif == Motif.WHISKERS || motif == Motif.WAR_PAINT || motif == Motif.FANG_MARK;
        }

        /** A design of the player. */
        Layer(int slot) {
            this(Motif.DRAWING);
            motif = Design.FIRST + slot;
            // On the chest, where its owner sees it.
            turn = 85;
        }

        Motif.Region region() {
            return Motif.Region.values()[region];
        }

        Layer copy() {
            Layer copy = new Layer();
            copy.motif = motif;
            copy.region = region;
            copy.turn = turn;
            copy.height = height;
            copy.size = size;
            copy.angle = angle;
            copy.ink = ink;
            copy.color = color;
            copy.flip = flip;
            copy.both = both;
            return copy;
        }
    }

    public List<Layer> layers = new ArrayList<>();
    public int beard, moustache, length = 7, volume = 7, beardColor = AUTO;
    /** Percent of the usual height, width and width of the shoulders: only what is seen. */
    public int tall = 100, wide = 100, shoulders = 100;
    /** Where the weapon is carried once put away (WeaponPlace); 0: where the server puts it. */
    public int weapon;
    /** The tattoo chosen at the server is not drawn. */
    public boolean hideServer;
    /** The drawings are kept but not shown. */
    public boolean hideOwn;

    /** Nothing to draw and nothing to say. */
    boolean plain() {
        return layers.isEmpty() && beard == 0 && moustache == 0 && !hideServer && weapon == 0 && usual(tall, wide, shoulders);
    }

    private static boolean usual(int... percents) {
        for (int percent : percents) if (percent != 100) return false;
        return true;
    }

    /** Slots of the designs made by the player that are on this look. */
    Set<Integer> designs() {
        Set<Integer> slots = new TreeSet<>();
        for (Layer layer : layers) if (Design.is(layer.motif)) slots.add(layer.motif - Design.FIRST);
        return slots;
    }

    boolean same(BodyLook other) {
        return Arrays.equals(bytes(), other.bytes());
    }

    BodyLook copy() {
        return read(bytes());
    }

    /** Nothing outside its bounds, whatever the file or the message said. */
    BodyLook clean() {
        if (layers == null) layers = new ArrayList<>();
        layers.removeIf(layer -> layer == null || layer.motif < 0 || layer.motif > 255);
        while (layers.size() > LAYERS) layers.remove(layers.size() - 1);
        for (Layer layer : layers) {
            layer.region = bound(layer.region, Motif.Region.values().length - 1);
            layer.turn &= 255;
            layer.height = bound(layer.height, 63);
            layer.size = bound(layer.size, 15);
            layer.angle &= 31;
            layer.ink = bound(layer.ink, 15);
            layer.color = color(layer.color);
        }
        beard = beard == Beard.OWN ? beard : bound(beard, Beard.BEARDS - 1);
        moustache = bound(moustache, Beard.MOUSTACHES - 1);
        length = bound(length, 15);
        volume = bound(volume, 15);
        beardColor = color(beardColor);
        tall = Math.max(SMALL, Math.min(LARGE, tall));
        wide = Math.max(SMALL, Math.min(LARGE, wide));
        shoulders = Math.max(SMALL, Math.min(LARGE, shoulders));
        weapon = bound(weapon, WeaponPlace.COUNT - 1);
        return this;
    }

    private static int bound(int value, int most) {
        return Math.max(0, Math.min(most, value));
    }

    private static int color(int color) {
        return color < 0 ? AUTO : rgb(pack(color & 0xFFFFFF));
    }

    /** Five bits per colour are enough for an ink, and the same for everyone. */
    static int pack(int rgb) {
        return rgb < 0 ? 0 : 0x8000 | (rgb >> 19 & 31) << 10 | (rgb >> 11 & 31) << 5 | rgb >> 3 & 31;
    }

    static int rgb(int packed) {
        if ((packed & 0x8000) == 0) return AUTO;
        int r = packed >> 10 & 31, g = packed >> 5 & 31, b = packed & 31;
        return (r << 3 | r >> 2) << 16 | (g << 3 | g >> 2) << 8 | b << 3 | b >> 2;
    }

    // ------------------------------------------------------------------ in bytes

    /** To keep. What came after the 3.1 is at the end, and only when it is used. */
    byte[] bytes() {
        byte[] said = said();
        if (weapon == 0) return said;
        byte[] out = Arrays.copyOf(said, said.length + 1);
        out[said.length] = (byte) weapon;
        return out;
    }

    /** As the 3.1 reads it: the rest is said in another message (Bodies). */
    byte[] said() {
        clean();
        byte[] out = new byte[HEAD + layers.size() * LAYER];
        out[0] = (byte) ((hideServer ? 16 : 0) | (hideOwn ? 32 : 0) | layers.size());
        out[1] = (byte) (beard << 4 | moustache);
        out[2] = (byte) (length << 4 | volume);
        int color = pack(beardColor);
        out[3] = (byte) (color >> 8);
        out[4] = (byte) color;
        out[5] = (byte) tall;
        out[6] = (byte) wide;
        out[7] = (byte) shoulders;
        int at = HEAD;
        for (Layer layer : layers) {
            color = pack(layer.color);
            out[at++] = (byte) layer.motif;
            out[at++] = (byte) (layer.region << 5 | layer.angle);
            out[at++] = (byte) layer.turn;
            out[at++] = (byte) (layer.height << 2 | (layer.flip ? 2 : 0) | (layer.both ? 1 : 0));
            out[at++] = (byte) (layer.size << 4 | layer.ink);
            out[at++] = (byte) (color >> 8);
            out[at++] = (byte) color;
        }
        return out;
    }

    /** Null when these bytes are not a look. */
    static BodyLook read(byte[] in) {
        if (in == null || in.length < HEAD) return null;
        int count = in[0] & 15;
        int end = HEAD + count * LAYER;
        if (count > LAYERS || in.length != end && in.length != end + 1) return null;
        BodyLook look = new BodyLook();
        if (in.length > end) look.weapon = in[end];
        look.hideServer = (in[0] & 16) != 0;
        look.hideOwn = (in[0] & 32) != 0;
        look.beard = (in[1] & 255) >> 4;
        look.moustache = in[1] & 15;
        look.length = (in[2] & 255) >> 4;
        look.volume = in[2] & 15;
        look.beardColor = rgb((in[3] & 255) << 8 | in[4] & 255);
        look.tall = in[5];
        look.wide = in[6];
        look.shoulders = in[7];
        for (int i = 0, at = HEAD; i < count; i++, at += LAYER) {
            Layer layer = new Layer();
            layer.motif = in[at] & 255;
            layer.region = (in[at + 1] & 255) >> 5;
            layer.angle = in[at + 1] & 31;
            layer.turn = in[at + 2] & 255;
            layer.height = (in[at + 3] & 255) >> 2;
            layer.flip = (in[at + 3] & 2) != 0;
            layer.both = (in[at + 3] & 1) != 0;
            layer.size = (in[at + 4] & 255) >> 4;
            layer.ink = in[at + 4] & 15;
            layer.color = rgb((in[at + 5] & 255) << 8 | in[at + 6] & 255);
            look.layers.add(layer);
        }
        return look.clean();
    }
}
