package fr.zenkaismputilities;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.mixin.ModelPartAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Avant-bras, bras, bas de jambe ou jambe cachés : ni peau, ni armure, ni objet tenu. Un manteau ou une cape restent, ils
 * couvrent tout le corps. Les autres joueurs du mod le reçoivent comme la garde-robe (Looks). Ta vue à la première personne ne change pas.
 */
public final class Limbs {
    private Limbs() {}

    /** Ajouté aux boîtes des modèles du jeu : de quoi en refaire une plus courte. */
    public interface Box {
        ModelPart.Cube zenkaismp$shorter(float cut);
    }

    /** Ce que cache le joueur dessiné, et l'état du membre en cours de dessin. */
    private static int value, level;
    private static float plane;
    private static Object open;
    private static boolean broken;

    // ------------------------------------------------------------------ le choix

    static int mine() {
        return Settings.get().hiddenLimbs;
    }

    static void next(int limb) {
        Settings s = Settings.get();
        s.hiddenLimbs = LimbLogic.with(s.hiddenLimbs, limb, (LimbLogic.level(s.hiddenLimbs, limb) + 1) % 3);
        Looks.limbsChanged();
    }

    private static int of(Player player) {
        player = MenuTwin.real(player);
        return player == Minecraft.getInstance().player ? mine() : Looks.limbs(player);
    }

    // ------------------------------------------------------------------ le dessin

    /** Avant de dessiner un joueur. Rend l'état d'avant, à redonner à la fin. */
    public static int player(Player player, Object renderer) {
        int before = value;
        value = player == null || broken || renderer.getClass().getSimpleName().contains("POV") ? 0 : of(player);
        level = 0;
        open = null;
        return before;
    }

    public static void restore(int before) {
        value = before;
        level = 0;
        open = null;
    }

    /** Avant chaque os. Vrai : rien à dessiner, même par les autres moyens. */
    public static boolean begin(Object bone) {
        if (value == 0 || level != 0) return false;
        try {
            int limb = LimbLogic.limb((String) call(bone, "getName"));
            int wanted = limb < 0 ? 0 : LimbLogic.level(value, limb);
            if (wanted == 0) return false;
            // GeckoLib inconnu : ses cubes ne passent pas par FastCubes, le membre entier disparaît.
            if (!(bone instanceof FastCubes.Bone)) return true;
            if (wanted == LimbLogic.HALF) {
                Float height = middle(bone);
                if (height == null) return false;
                plane = height;
            }
            level = wanted;
            open = bone;
            return false;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            value = level = 0;
            ZenkaiSMPUtilities.LOGGER.warn("Hidden limbs stopped, the body changed", e);
            return false;
        }
    }

    public static void end(Object bone) {
        if (open != bone) return;
        open = null;
        level = 0;
    }

    public static boolean hidden() {
        return level != 0;
    }

    static boolean whole() {
        return level == LimbLogic.WHOLE;
    }

    /** Sur un membre caché, une partie seulement des calques : le manteau et la cape, qui ont besoin du bras pour se placer, et pour une moitié l'armure et les pièces de race. */
    public static boolean layers(Object renderer, Object... with) {
        if (level == 0) return false;
        try {
            for (Object layer : (List<?>) call(renderer, "getRenderLayers")) {
                String name = layer.getClass().getSimpleName();
                boolean kept = name.equals("SobretudoGeoLayer") || name.equals("CapaGeoLayer") || level == LimbLogic.HALF && (name.equals("DMZPlayerArmorLayer") || name.equals("DMZRacePartsLayer"));
                if (kept) DRAW.get(layer.getClass()).invoke(layer, with);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("Hidden limbs stopped, a layer changed", e);
        }
        return true;
    }

    private static final ClassValue<Method> DRAW = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            for (Method method : type.getMethods())
                if (method.getName().equals("renderForBone") && method.isBridge()) return method;
            for (Method method : type.getMethods())
                if (method.getName().equals("renderForBone")) return method;
            throw new IllegalStateException("renderForBone: " + type);
        }
    };

    // ------------------------------------------------------------------ cubes de GeckoLib

    private record Cut(float plane, CubeShape shape) {}

    private static final Map<Object, Cut> CUTS = new MapMaker().weakKeys().makeMap(); // Par identité, comme BigBody.
    private static final Map<Object, Float> MIDDLES = new MapMaker().weakKeys().makeMap();

    /** Milieu du membre, dans le repère du modèle. Null : aucun cube. */
    private static Float middle(Object bone) throws ReflectiveOperationException {
        Float known = MIDDLES.get(bone);
        if (known != null) return known;
        CubeShape shape = FastCubes.copy(bone);
        if (shape.quads == 0) return null;
        List<Float> heights = new ArrayList<>();
        for (CubeShape.Cube cube : shape.cubes) for (float h : heights(cube, 0)) heights.add(h);
        float[] all = new float[heights.size()];
        for (int i = 0; i < all.length; i++) all[i] = heights.get(i);
        MIDDLES.put(bone, known = LimbLogic.middle(all));
        return known;
    }

    /** Hauteur de chaque sommet au-dessus de la coupe, rotation du cube comprise. */
    private static float[] heights(CubeShape.Cube cube, float plane) {
        Matrix4f turn = new Matrix4f().translate(cube.px(), cube.py(), cube.pz());
        if (cube.z() != null) turn.rotate(cube.z());
        if (cube.y() != null) turn.rotate(cube.y());
        if (cube.x() != null) turn.rotate(cube.x());
        turn.translate(cube.ax(), cube.ay(), cube.az());
        float[] at = cube.points(), out = new float[at.length / LimbLogic.SIZE];
        Vector3f point = new Vector3f();
        for (int i = 0, k = 0; i < out.length; i++, k += LimbLogic.SIZE) {
            float h = turn.transformPosition(point.set(at[k], at[k + 1], at[k + 2])).y - plane;
            out[i] = Math.abs(h) < 1e-5f ? 0 : h;
        }
        return out;
    }

    static CubeShape cut(Object bone) throws ReflectiveOperationException {
        Cut known = CUTS.get(bone);
        if (known == null || known.plane != plane) {
            List<CubeShape.Cube> kept = new ArrayList<>();
            for (CubeShape.Cube cube : FastCubes.copy(bone).cubes) {
                CubeShape.Cube part = cut(cube, heights(cube, plane));
                if (part != null) kept.add(part);
            }
            CUTS.put(bone, known = new Cut(plane, new CubeShape(kept.toArray(new CubeShape.Cube[0]))));
        }
        return known.shape;
    }

    private static CubeShape.Cube cut(CubeShape.Cube cube, float[] above) {
        float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
        for (float h : above) {
            low = Math.min(low, h);
            high = Math.max(high, h);
        }
        if (low >= 0) return cube;
        if (high <= 0) return null;
        List<float[]> faces = new ArrayList<>();
        List<Integer> sides = new ArrayList<>();
        boolean straight = cube.x() == null && cube.y() == null && cube.z() == null;
        for (int face = 0; face < above.length / 4; face++) {
            int from = face * 4 * LimbLogic.SIZE;
            float[] mine = {above[face * 4], above[face * 4 + 1], above[face * 4 + 2], above[face * 4 + 3]};
            boolean bottom = straight;
            for (float h : mine) bottom &= h - low < 1e-4f;
            float[] kept;
            if (bottom) {
                // Le dessous remonte à la coupe : le moignon est fermé, avec l'image de la main ou du pied.
                kept = java.util.Arrays.copyOfRange(cube.points(), from, from + 4 * LimbLogic.SIZE);
                for (int i = 1; i < kept.length; i += LimbLogic.SIZE) kept[i] -= low;
            } else kept = LimbLogic.clip(cube.points(), from, mine);
            for (int i = 0; i < kept.length; i += 4 * LimbLogic.SIZE) {
                faces.add(java.util.Arrays.copyOfRange(kept, i, i + 4 * LimbLogic.SIZE));
                sides.add(face);
            }
        }
        float[] normals = new float[faces.size() * 3], points = new float[faces.size() * 4 * LimbLogic.SIZE];
        for (int i = 0; i < faces.size(); i++) {
            System.arraycopy(cube.normals(), sides.get(i) * 3, normals, i * 3, 3);
            System.arraycopy(faces.get(i), 0, points, i * 4 * LimbLogic.SIZE, 4 * LimbLogic.SIZE);
        }
        return new CubeShape.Cube(cube.source(), cube.px(), cube.py(), cube.pz(), cube.ax(), cube.ay(), cube.az(), cube.z(), cube.y(), cube.x(),
                cube.flatX(), cube.flatY(), cube.flatZ(), normals, points);
    }

    /** Tampon que FastCubes ne sait pas remplir : les mêmes sommets, un par un. */
    static void emit(CubeShape shape, PoseStack stack, VertexConsumer to, int light, int overlay, float r, float g, float b, float a) {
        Matrix4f pose = new Matrix4f();
        org.joml.Matrix3f normal = new org.joml.Matrix3f();
        Vector3f at = new Vector3f(), n = new Vector3f();
        for (CubeShape.Cube cube : shape.cubes) {
            pose.set(stack.last().pose()).translate(cube.px(), cube.py(), cube.pz());
            normal.set(stack.last().normal());
            for (var turn : new org.joml.Quaternionf[]{cube.z(), cube.y(), cube.x()}) {
                if (turn == null) continue;
                pose.rotate(turn);
                normal.rotate(turn);
            }
            pose.translate(cube.ax(), cube.ay(), cube.az());
            float[] points = cube.points();
            for (int k = 0; k < points.length; k += LimbLogic.SIZE) {
                int face = k / (4 * LimbLogic.SIZE) * 3;
                normal.transform(n.set(cube.normals()[face], cube.normals()[face + 1], cube.normals()[face + 2]));
                pose.transformPosition(at.set(points[k], points[k + 1], points[k + 2]));
                to.vertex(at.x, at.y, at.z, r, g, b, a, points[k + 3], points[k + 4], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    // ------------------------------------------------------------------ armures, faites des modèles du jeu

    private record Short(float cut, ModelPart part) {}

    private static final Map<ModelPart, Short> PARTS = new MapMaker().weakKeys().makeMap();

    /** Manche ou jambière coupée à la même hauteur que le membre. bone : l'os d'armure qu'elle recouvre. */
    public static ModelPart armor(ModelPart part, Object bone) {
        if (level != LimbLogic.HALF) return part;
        List<ModelPart.Cube> cubes = ((ModelPartAccess) (Object) part).zenkaismp$cubes();
        if (cubes.isEmpty()) return part;
        try {
            CubeShape shape = FastCubes.copy(bone);
            if (shape.quads == 0) return part;
            float[] box = heights(shape.cubes[0], 0);
            float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
            for (float h : box) {
                low = Math.min(low, h);
                high = Math.max(high, h);
            }
            ModelPart.Cube first = cubes.get(0);
            float cut = first.minY + (high - plane) / Math.max(1e-4f, high - low) * (first.maxY - first.minY);
            Short known = PARTS.get(part);
            if (known == null || known.cut != cut) PARTS.put(part, known = new Short(cut, shorter(part, cut)));
            pose(part, known.part);
            return known.part;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("Hidden limbs stopped, an armor changed", e);
            return part;
        }
    }

    private static ModelPart shorter(ModelPart part, float cut) {
        List<ModelPart.Cube> cubes = new ArrayList<>();
        for (ModelPart.Cube cube : ((ModelPartAccess) (Object) part).zenkaismp$cubes()) {
            ModelPart.Cube left = ((Box) cube).zenkaismp$shorter(cut);
            if (left != null) cubes.add(left);
        }
        Map<String, ModelPart> children = new HashMap<>();
        ((ModelPartAccess) (Object) part).zenkaismp$children().forEach((name, child) -> {
            // Une pièce penchée ne se coupe pas : elle reste si elle tient au-dessus.
            boolean straight = child.xRot == 0 && child.zRot == 0;
            if (straight) children.put(name, shorter(child, cut - child.y));
            else if (child.y < cut) children.put(name, child);
        });
        return new ModelPart(cubes, children);
    }

    private static void pose(ModelPart from, ModelPart to) {
        if (from == to) return;
        to.copyFrom(from);
        to.visible = from.visible;
        to.skipDraw = from.skipDraw;
        ((ModelPartAccess) (Object) from).zenkaismp$children().forEach((name, child) -> {
            ModelPart copy = ((ModelPartAccess) (Object) to).zenkaismp$children().get(name);
            if (copy != null) pose(child, copy);
        });
    }

    private static final ClassValue<Map<String, Method>> CALLS = new ClassValue<>() {
        @Override
        protected Map<String, Method> computeValue(Class<?> type) {
            return new HashMap<>();
        }
    };

    private static Object call(Object on, String name) throws ReflectiveOperationException {
        Map<String, Method> known = CALLS.get(on.getClass());
        Method method = known.get(name);
        if (method == null) known.put(name, method = on.getClass().getMethod(name));
        return method.invoke(on);
    }
}
