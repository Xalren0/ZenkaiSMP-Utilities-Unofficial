package fr.zenkaismputilities.body;

import fr.zenkaismputilities.body.Motif.Region;
import java.util.ArrayList;
import java.util.List;

/**
 * Where a body keeps its skin on its image. The races and forms of the server do not all follow the layout of a Minecraft skin: this moves a
 * sheet painted for a Minecraft skin to the places that the body really shows. Built from the faces of the model, without Minecraft.
 */
final class Layout {
    /** One box of the model: its size in blocks, and its four sides. x grows towards the left of the character when left is true. */
    record Box(Region region, float x0, float y0, float z0, float x1, float y1, float z1, List<Side> sides) {
        float wide() {
            return x1 - x0;
        }

        float volume() {
            return wide() * (y1 - y0) * (z1 - z0);
        }
    }

    /** Corners: x, y, z, u, v for each; u and v from 0 to 1. Normal along x or z. */
    record Side(float nx, float nz, float[] corners) {}

    /** One rectangle of the image: where it is, and which part of the sheet it shows. */
    private record Patch(int face, Region region, double u0, double v0, double u1, double v1, double s0, double t0, double s1, double t1) {}

    private final List<Patch> patches = new ArrayList<>();
    final int side;

    /** scale: how many times larger than a Minecraft skin the image of this body is. */
    private Layout(int scale) {
        side = BodyPaint.SIDE * Math.max(1, Math.min(2, scale));
    }

    /** Null when the body is laid out like a Minecraft skin. left: x grows towards the left of the character. */
    static Layout of(List<Box> boxes, boolean left, int scale) {
        Layout layout = new Layout(scale);
        boolean usual = true;
        for (Region region : Region.values()) {
            Box main = null;
            for (Box box : boxes) if (box.region == region && (main == null || box.volume() > main.volume())) main = box;
            if (main == null) continue;
            float top = main.y1, floor = main.y0;
            if (region != Region.HEAD) for (Box box : boxes) {
                if (box.region != region || box.wide() < main.wide() * 0.6f) continue;
                top = Math.max(top, box.y1);
                floor = Math.min(floor, box.y0);
            }
            for (Box box : boxes) {
                if (box.region != region || box.volume() < main.volume() * 0.02f) continue;
                Box frame = box.wide() < main.wide() * 0.6f ? main : box;
                for (Side part : box.sides) {
                    Patch patch = patch(region, part, frame, top, floor, left);
                    if (patch == null) continue;
                    layout.patches.add(patch);
                    usual &= BodyPaint.usual(region, patch.face, patch.u0, patch.v0, patch.u1, patch.v1, patch.t0, patch.t1);
                }
            }
        }
        return usual || layout.patches.isEmpty() ? null : layout;
    }

    private static Patch patch(Region region, Side part, Box box, float top, float floor, boolean left) {
        // Right, front, left, back: the order of a skin. The front looks towards -z.
        int face = Math.abs(part.nz) > 0.9f ? part.nz < 0 ? 1 : 3 : Math.abs(part.nx) > 0.9f ? part.nx > 0 == left ? 2 : 0 : -1;
        if (face < 0) return null;
        double u0 = 9, v0 = 9, u1 = -9, v1 = -9, s0 = 0, s1 = 0, t0 = 0, t1 = 0;
        float[] c = part.corners;
        for (int i = 0; i < c.length; i += 5) {
            double back = (c[i + 2] - box.z0) / (box.z1 - box.z0), across = (c[i] - box.x0) / (box.x1 - box.x0);
            if (!left) across = 1 - across;
            double s = clamp(switch (face) {
                case 0 -> 1 - back;
                case 1 -> across;
                case 2 -> back;
                default -> 1 - across;
            }), t = clamp((top - c[i + 1]) / (top - floor));
            if (c[i + 3] < u0 - 1e-6) {
                u0 = c[i + 3];
                s0 = s;
            }
            if (c[i + 3] > u1 + 1e-6) {
                u1 = c[i + 3];
                s1 = s;
            }
            if (c[i + 4] < v0 - 1e-6) {
                v0 = c[i + 4];
                t0 = t;
            }
            if (c[i + 4] > v1 + 1e-6) {
                v1 = c[i + 4];
                t1 = t;
            }
        }
        boolean nothing = u1 - u0 < 1e-4 || v1 - v0 < 1e-4 || Math.abs(s1 - s0) < 0.02 || Math.abs(t1 - t0) < 0.002;
        return nothing || u0 < -0.001 || v0 < -0.001 || u1 > 1.001 || v1 > 1.001 ? null : new Patch(face, region, u0, v0, u1, v1, s0, t0, s1, t1);
    }

    private static double clamp(double value) {
        return value < 0 ? 0 : value > 1 ? 1 : value;
    }

    /** The same sheet, moved. Two limbs that share their image show the same drawings. */
    int[] move(int[] sheet) {
        int[] out = new int[side * side];
        for (Patch p : patches) {
            int x0 = (int) Math.round(p.u0 * side), x1 = (int) Math.round(p.u1 * side), y0 = (int) Math.round(p.v0 * side),
                    y1 = (int) Math.round(p.v1 * side);
            for (int y = Math.max(0, y0); y < Math.min(side, y1); y++) {
                double t = p.t0 + (p.t1 - p.t0) * (y + 0.5 - y0) / (y1 - y0);
                for (int x = Math.max(0, x0); x < Math.min(side, x1); x++) {
                    int argb = BodyPaint.at(sheet, p.region, p.face, p.s0 + (p.s1 - p.s0) * (x + 0.5 - x0) / (x1 - x0), t);
                    if (argb >>> 24 > out[y * side + x] >>> 24) out[y * side + x] = argb;
                }
            }
        }
        return out;
    }
}
