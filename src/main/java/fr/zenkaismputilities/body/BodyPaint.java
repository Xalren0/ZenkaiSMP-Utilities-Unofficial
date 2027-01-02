package fr.zenkaismputilities.body;

import fr.zenkaismputilities.body.Motif.Region;
import java.util.function.Function;
import java.util.function.IntFunction;

/** Puts the drawings of a look on a sheet laid out like a skin. Eight points per pixel of the skin: twice as fine as the server's. */
final class BodyPaint {
    private BodyPaint() {}

    static final int FINE = 8, SIDE = 64 * FINE;
    /** Middle of the chest on the strip of the torso. */
    private static final double TORSO_FRONT = 8 / 24.0 * 256;
    private static final int INK = 0x1C1A20, FLESH = 0xB4574A;

    /** Inks of the creator, by number, and the first ones of the palettes. A new one goes at the end. */
    static final int[] COLORS = {0x1C1A20, 0x4A4A52, 0xB4B4BC, 0xF4F4F4, 0x6E1A1A, 0xC62828, 0xE8792B, 0xF2C230, 0x2E7D32, 0x1E88A8, 0x2B4FB8,
            0x7B3FB0, 0xD65A9A, 0x3A2416, 0x7A4A24, 0xC48A3C};
    /** In the place of a color: takes away what is under it. */
    private static final int ERASE = -2;

    /** Ink of a drawing: how much (alpha) and how light it is, from 0 to 255. colors: of each point, or null for a single ink. */
    record Mask(int w, int h, byte[] alpha, byte[] light, int[] colors) {}

    /** One side of a part of the body: its place on the sheet, and its place on the strip. */
    private record Face(int u, int v, int w, int from, int wide) {}

    /** right, top: corner of the part on the skin; the four sides follow one another. */
    private static Face[] faces(Region region, boolean slim) {
        return switch (region) {
            case HEAD -> sides(0, 8, 8, 8, 8);
            case TORSO -> sides(16, 20, 4, 8, 8);
            case RIGHT_ARM -> sides(40, 20, 4, 4, slim ? 3 : 4);
            case LEFT_ARM -> sides(32, 52, 4, 4, slim ? 3 : 4);
            case RIGHT_LEG -> sides(0, 20, 4, 4, 4);
            case LEFT_LEG -> sides(16, 52, 4, 4, 4);
        };
    }

    /** deep and wide: sides and front on the strip; real: width of the front on the skin, smaller for thin arms. */
    private static Face[] sides(int u, int v, int deep, int wide, int real) {
        return new Face[]{new Face(u, v, deep, 0, deep), new Face(u + deep, v, real, deep, wide),
                new Face(u + deep + real, v, deep, deep + wide, deep), new Face(u + 2 * deep + real, v, real, 2 * deep + wide, wide)};
    }

    /** Point of a sheet, s and t from 0 to 1 on one side of a part of the body. */
    static int at(int[] sheet, Region region, int side, double s, double t) {
        Face face = faces(region, false)[side];
        int x = Math.min(face.w * FINE - 1, (int) (s * face.w * FINE)), y = Math.min(region.tall * FINE - 1, (int) (t * region.tall * FINE));
        return sheet[(face.v * FINE + y) * SIDE + face.u * FINE + x];
    }

    /** True when this rectangle of an image is where a Minecraft skin has it, with wide or thin arms. */
    static boolean usual(Region region, int side, double u0, double v0, double u1, double v1, double t0, double t1) {
        for (int thin = 0; thin < 2; thin++) {
            Face face = faces(region, thin == 1)[side];
            if (u0 * 64 > face.u - 0.3 && u1 * 64 < face.u + face.w + 0.3 && Math.abs(v0 * 64 - face.v - t0 * region.tall) < 1.6
                    && Math.abs(v1 * 64 - face.v - t1 * region.tall) < 1.6) return true;
        }
        return false;
    }

    /** Width in pixels of the skin for each size. */
    static double width(int size) {
        return 1.5 * Math.pow(1.19, size);
    }

    /** ARGB, SIDE x SIDE. */
    static int[] sheet(BodyLook look, boolean slim, Function<BodyLook.Layer, Mask> masks) {
        int[] out = new int[SIDE * SIDE];
        for (BodyLook.Layer layer : look.layers) {
            Motif motif = Design.is(layer.motif) ? Motif.DRAWING : Motif.of(layer.motif);
            Mask mask = motif == null ? null : masks.apply(layer);
            if (mask == null) continue;
            paint(out, layer, motif, mask, slim, layer.region(), layer.turn, layer.flip);
            if (!layer.both) continue;
            // On a limb: the same on the other one. On the head and the torso: on the other side of the same one.
            Region region = layer.region(), other = region.other();
            int turn = region.limb() ? mirror(layer.turn, 96) : mirror(layer.turn, region == Region.HEAD ? 96 : TORSO_FRONT);
            paint(out, layer, motif, mask, slim, other, turn, !layer.flip);
        }
        return out;
    }

    private static int mirror(int turn, double front) {
        return (int) Math.round(2 * front - turn) & 255;
    }

    private static void paint(int[] out, BodyLook.Layer layer, Motif motif, Mask mask, boolean slim, Region region, int turn, boolean flip) {
        boolean sleeve = motif.kind == Motif.Kind.SLEEVE;
        double around = region.around, tall = region.tall;
        double cx = turn / 256.0 * around, cy = tall / 2 + (layer.height - 32) / 32.0 * (tall / 2 + 2);
        double wide = sleeve ? around : width(layer.size), high = sleeve ? 12 * sleeveHeight(layer.size) : wide * mask.h / mask.w;
        double angle = sleeve ? 0 : layer.angle * Math.PI / 16 * (flip ? -1 : 1), cos = Math.cos(angle), sin = Math.sin(angle);
        boolean colored = layer.color < 0 && mask.colors != null;
        int color = colored ? BodyLook.AUTO : layer.color >= 0 ? layer.color : motif.kind == Motif.Kind.SCAR ? FLESH : INK;
        double strength = 0.25 + 0.75 * layer.ink / 15;
        for (Face face : faces(region, slim)) {
            int w = face.w * FINE, h = region.tall * FINE;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                double dx = face.from + (x + 0.5) / w * face.wide - cx, dy = (y + 0.5) / FINE - cy;
                dx -= Math.rint(dx / around) * around;
                double sx = (dx * cos + dy * sin) / wide + 0.5, sy = (dy * cos - dx * sin) / high + 0.5;
                if (sleeve) sx -= Math.floor(sx);
                if (sx < 0 || sy < 0 || sx >= 1 || sy >= 1) continue;
                blend(out, (face.v * FINE + y) * SIDE + face.u * FINE + x, mask, flip ? 1 - sx : sx, sy, sleeve, color, strength,
                        0.5 * mask.w / (wide * FINE), 0.5 * mask.w / (wide * FINE));
            }
        }
    }

    private static double sleeveHeight(int size) {
        return 0.5 + size / 16.0;
    }

    /** reach: points of the mask under one point of the sheet, on each side. color: AUTO for the ones of the mask, or ERASE. */
    private static void blend(int[] out, int at, Mask mask, double sx, double sy, boolean loop, int color, double strength, double reachX,
            double reachY) {
        double mx = sx * mask.w - 0.5, my = sy * mask.h - 0.5, rx = Math.max(0.5, reachX), ry = Math.max(0.5, reachY);
        int x0 = (int) Math.ceil(mx - rx - 0.001), x1 = (int) Math.floor(mx + rx + 0.001), y0 = (int) Math.ceil(my - ry - 0.001),
                y1 = (int) Math.floor(my + ry + 0.001), n = 0, sum = 0, light = 0, red = 0, green = 0, blue = 0;
        for (int j = y0; j <= y1; j++) for (int i = x0; i <= x1; i++) {
            n++;
            int x = loop ? Math.floorMod(i, mask.w) : i;
            if (x < 0 || j < 0 || x >= mask.w || j >= mask.h) continue;
            int a = mask.alpha[j * mask.w + x] & 255;
            if (a == 0) continue;
            sum += a;
            if (color == BodyLook.AUTO) {
                int rgb = mask.colors[j * mask.w + x];
                red += a * (rgb >> 16 & 255);
                green += a * (rgb >> 8 & 255);
                blue += a * (rgb & 255);
            }
            light += a * (mask.light[j * mask.w + x] & 255);
        }
        if (sum == 0 || n == 0) return;
        double a = sum / (255.0 * n) * strength, l = light / (255.0 * sum);
        int under = out[at], ua = under >>> 24;
        if (color == ERASE) {
            out[at] = (int) Math.round(ua * (1 - a)) << 24 | under & 0xFFFFFF;
            return;
        }
        if (color == BodyLook.AUTO) color = red / sum << 16 | green / sum << 8 | blue / sum;
        double ub = ua / 255.0 * (1 - a), all = a + ub;
        int argb = (int) Math.round(all * 255) << 24;
        for (int shift = 0; shift <= 16; shift += 8)
            argb |= (int) Math.round(((color >> shift & 255) * l * a + (under >> shift & 255) * ub) / all) << shift;
        out[at] = argb;
    }

    /**
     * Shaved beard, painted on the skin in white to take the color of the hair: points, more of them for a longer one. The upper lip and the
     * lower half of the face.
     */
    static int[] stubble(int length) {
        int[] out = new int[SIDE * SIDE];
        java.util.Random random = new java.util.Random(7);
        int half = FINE / 2;
        for (Face face : faces(Region.HEAD, false)) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < face.w * 2; x++) {
                // In pixels of the face, from its middle; the back of the head has none.
                double around = Math.abs((face.from + x / 2.0 + 0.25 + 4) % 32 - 16), down = y / 2.0 + 0.25;
                double noise = random.nextDouble();
                if (around > 9.2) continue;
                double edge = around < 4 ? 5.9 - Math.max(0, around - 1.9) * 0.1 : 5.6 - (around - 4) * 0.35;
                boolean lip = around < 2.2 && down > 5 && down < 5.5, mouth = around < 1.3 && down > 5.5 && down < 6.5;
                double cover = mouth ? 0 : lip ? 0.75 : down > edge ? Math.min(1, 0.6 + (down - edge) * 0.4) : 0;
                if (cover == 0) continue;
                int alpha = (int) (255 * cover * (0.22 + 0.5 * length / 15) * (0.55 + 0.45 * noise)), light = (int) (200 + 55 * noise);
                for (int j = 0; j < half; j++) for (int i = 0; i < half; i++)
                    out[(face.v * FINE + y * half + j) * SIDE + face.u * FINE + x * half + i] = alpha << 24 | light << 16 | light << 8 | light;
            }
        }
        return out;
    }

    /** The design of a player, ARGB, side x side points. shapes: image of each shape, null for one of a later version. */
    static int[] design(Design design, int side, IntFunction<Mask> shapes) {
        int[] out = new int[side * side];
        for (Design.Piece piece : design.pieces) {
            Mask mask = Shape.known(piece.shape) ? shapes.apply(piece.shape) : null;
            if (mask == null) continue;
            double wide = piece.width(), tall = piece.height(), cx = piece.centerX(), cy = piece.centerY(), cos = Math.cos(piece.turn()),
                    sin = Math.sin(piece.turn()), far = Math.hypot(wide, tall) / 2, reachX = 0.5 * mask.w / (wide * side), reachY = 0.5 * mask.h / (tall * side);
            int color = piece.color == Design.ERASER ? ERASE : Design.rgb(piece.color);
            for (Design.Copy copy : Design.copies(piece)) for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
                double px = (x + 0.5) / side, py = (y + 0.5) / side, dx = copy.x(px, py) - cx, dy = copy.y(px, py) - cy;
                if (Math.abs(dx) > far || Math.abs(dy) > far) continue;
                double sx = (dx * cos + dy * sin) / wide + 0.5, sy = (dy * cos - dx * sin) / tall + 0.5;
                if (sx < 0 || sy < 0 || sx >= 1 || sy >= 1) continue;
                blend(out, y * side + x, mask, piece.flip ? 1 - sx : sx, sy, false, color, 1, reachX, reachY);
            }
        }
        return out;
    }

    /** The same one as the ink of a tattoo. */
    static Mask mask(Design design, IntFunction<Mask> shapes) {
        int side = 192;
        int[] argb = design(design, side, shapes);
        byte[] alpha = new byte[argb.length], light = new byte[argb.length];
        java.util.Arrays.fill(light, (byte) 255);
        for (int i = 0; i < argb.length; i++) alpha[i] = (byte) (argb[i] >>> 24);
        return new Mask(side, side, alpha, light, argb);
    }
}
