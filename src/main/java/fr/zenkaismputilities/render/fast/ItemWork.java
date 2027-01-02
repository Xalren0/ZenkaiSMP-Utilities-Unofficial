package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.render.GlowHoles;
import fr.zenkaismputilities.render.GlowMask;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

/**
 * 3D items worn by players (hats, back, shoulders, weapons): hundreds of fixed faces, to be turned for each player. Another core takes
 * care of them, with the computations of Embeddium and Oculus, then they are copied in their turn. CompatPlugin sets the calls, when the
 * classes are the ones that were checked.
 */
public final class ItemWork extends LateWork {
    /** Added to ItemRenderer when the rendering mods are the ones that were checked. */
    public interface Ready {}

    /** Below this, writing right away costs less. */
    private static final int WORTH = 16;
    private static final ArrayDeque<ItemWork> SPARE = new ArrayDeque<>();
    private static final MethodHandle DRAW, HAT, NORMAL, SHOWN, PACK, WIDE;
    private static final Collector COLLECTOR = new Collector();

    /** Faces that share the same place. */
    private static final class Part {
        final PoseStack.Pose pose = new PoseStack().last();
        final List<BakedQuad> quads = new ArrayList<>();
        int[] colors = new int[0];
        float r, g, b, a;
        int light, overlay;
        boolean plain, own;
    }

    private final List<Part> parts = new ArrayList<>();
    private int used;

    private ItemWork() {}

    private Part part(PoseStack.Pose from, int light, int overlay) {
        if (used == parts.size()) parts.add(new Part());
        Part part = parts.get(used++);
        part.quads.clear();
        part.pose.pose().set(from.pose());
        part.pose.normal().set(from.normal());
        part.light = light;
        part.overlay = overlay;
        return part;
    }

    private static ItemWork next() {
        ItemWork work = SPARE.isEmpty() ? new ItemWork() : SPARE.pop();
        work.used = 0;
        return work;
    }

    /** Replaces renderBakedItemQuads(...), added by Embeddium to ItemRenderer. */
    public static void draw(ItemRenderer renderer, PoseStack.Pose pose, Object writer, List<BakedQuad> quads, ItemStack stack,
            ItemColor tint,
            int light, int overlay) throws Throwable {
        if (!usable() || !(writer instanceof VertexConsumer buffer) || !LateWork.targets(buffer) || !LateWork.plain(wide())
                || quads.size() < WORTH && !LateWork.waiting()) {
            DRAW.invokeExact(renderer, pose, writer, (List<?>) quads, stack, tint, light, overlay);
            return;
        }
        ItemWork work = next();
        Part part = work.part(pose, light, overlay);
        part.plain = true;
        part.own = tint != null;
        int size = quads.size(), n = 0;
        if (!part.own) {
            part.quads.addAll(quads);
            for (TextureAtlasSprite sprite : ItemImages.of(quads)) SHOWN.invokeExact(sprite);
            work.submit(buffer);
            return;
        }
        if (part.colors.length < size) part.colors = new int[size];
        TextureAtlasSprite last = null;
        for (int i = 0; i < size; i++) {
            BakedQuad quad = quads.get(i);
            if (quad.getVertices().length < 32) continue;
            part.colors[n] = quad.getTintIndex() == -1 ? -1
                    : Integer.reverseBytes(tint.getColor(stack, quad.getTintIndex()) << 8 | 255);
            part.quads.add(quad);
            n++;
            TextureAtlasSprite sprite = quad.getSprite();
            if (sprite != last) SHOWN.invokeExact(last = sprite);
        }
        work.submit(buffer);
    }

    /**
     * Item that also goes into a glowing outline, or its effects that do not: the faces are noted by the buffer returned here, then
     * submit(). A small one also goes there behind another, otherwise the game would have to wait for it. Null: as usual.
     */
    public static VertexConsumer note(VertexConsumer buffer, int size) {
        if (COLLECTOR.work != null || !usable() || !LateWork.targets(buffer) || size < WORTH && !LateWork.waiting()) return null;
        COLLECTOR.work = next();
        return COLLECTOR;
    }

    /** End of note(). False: the drawing failed. */
    public static void noted(VertexConsumer buffer, boolean drawn) {
        ItemWork work = COLLECTOR.work;
        COLLECTOR.work = null;
        if (!drawn || !LateWork.targets(buffer)) {
            work.done();
            return;
        }
        try {
            work.submit(buffer);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** Replaces malha.desenha(...) in ChapeuFisica: a swinging hat, in several pieces. */
    public static void hat(Object shape, Object swing, PoseStack pose, VertexConsumer buffer, int light) throws Throwable {
        if (!usable() || !LateWork.targets(buffer)) {
            HAT.invokeExact(shape, swing, pose, buffer, light);
            return;
        }
        // Its effects do not go into the glowing outline (GlowMask).
        ItemWork work = COLLECTOR.work = next(), effects = COLLECTOR.effects = GlowMask.masked(buffer) ? next() : null;
        try {
            HAT.invokeExact(shape, swing, pose, (VertexConsumer) COLLECTOR, light);
        } finally {
            COLLECTOR.work = COLLECTOR.effects = null;
        }
        if (LateWork.targets(buffer)) work.submit();
        if (effects == null) return;
        VertexConsumer bare = effects.used == 0 ? null : GlowMask.bare(buffer);
        if (bare != null && LateWork.targets(bare)) effects.submit();
        else effects.done();
    }

    /** Notes the faces instead of writing them. */
    private static final class Collector extends Sink {
        private ItemWork work, effects;

        @Override
        public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float r, float g, float b, float a, int light, int overlay,
                boolean own) {
            ItemWork work = effects != null && GlowMask.effect(quad) ? effects : this.work;
            if (work == effects) GlowHoles.add(pose.pose(), quad);
            Part part = work.used == 0 ? null : work.parts.get(work.used - 1);
            if (part == null || !part.pose.pose().equals(pose.pose()) || !part.pose.normal().equals(pose.normal()) || part.r != r
                    || part.g != g
                    || part.b != b || part.a != a || part.light != light || part.overlay != overlay || part.own != own) {
                part = work.part(pose, light, overlay);
                part.plain = false;
                part.r = r;
                part.g = g;
                part.b = b;
                part.a = a;
                part.own = own;
            }
            part.quads.add(quad);
        }
    }

    @Override
    protected void compute() throws Throwable {
        for (int i = 0; i < used; i++) {
            Part part = parts.get(i);
            List<BakedQuad> quads = part.quads;
            for (int k = 0, n = quads.size(); k < n; k++) {
                if (part.plain && quads.get(k).getVertices().length < 32) continue;
                if (part.plain) sink.quad(part.pose.pose(), part.pose.normal(), quads.get(k), part.own ? part.colors[k] : -1,
                        part.light, part.overlay);
                else {
                    sink.face(part.pose.pose(), quads.get(k));
                    sink.putBulkData(part.pose, quads.get(k), part.r, part.g, part.b, part.a, part.light, part.overlay, part.own);
                }
            }
        }
    }

    @Override protected void computed() {}

    @Override
    protected void done() {
        for (int i = 0; i < used; i++) parts.get(i).quads.clear();
        SPARE.push(this);
    }

    /** An item face, like Embeddium's BakedModelEncoder (36 bytes) or Oculus's EntityVertex (56 bytes). */
    static void write(long p, boolean wide, Matrix4f m, Matrix3f k, BakedQuad quad, int tint, int light, int overlay,
            int ids, short item) throws Throwable {
        int[] v = quad.getVertices();
        int size = wide ? FastVertex.SIZE : 36, base = (int) NORMAL.invokeExact(quad), flat = wide ? 0 : normal(k, base);
        float nx = 0, ny = 0, nz = 0;
        for (int i = 0, o = 0; i < 4; i++, o += 8) {
            long at = p + (long) i * size;
            float x = Float.intBitsToFloat(v[o]), y = Float.intBitsToFloat(v[o + 1]), z = Float.intBitsToFloat(v[o + 2]);
            MemoryUtil.memPutFloat(at, m.m00() * x + m.m10() * y + m.m20() * z + m.m30());
            MemoryUtil.memPutFloat(at + 4, m.m01() * x + m.m11() * y + m.m21() * z + m.m31());
            MemoryUtil.memPutFloat(at + 8, m.m02() * x + m.m12() * y + m.m22() * z + m.m32());
            MemoryUtil.memPutInt(at + 12, times(v[o + 3], tint));
            MemoryUtil.memPutInt(at + 16, v[o + 4]);
            MemoryUtil.memPutInt(at + 20, v[o + 5]);
            MemoryUtil.memPutInt(at + 24, overlay);
            MemoryUtil.memPutInt(at + 28, brighter(v[o + 6], light));
            int own = v[o + 7];
            boolean none = (own & 0xFFFFFF) == 0;
            if (!wide) {
                MemoryUtil.memPutInt(at + 32, none ? flat : normal(k, own));
                continue;
            }
            int n = none ? base : own;
            float ax = (byte) n * NORM, ay = (byte) (n >> 8) * NORM, az = (byte) (n >> 16) * NORM;
            nx = k.m00() * ax + k.m10() * ay + k.m20() * az;
            ny = k.m01() * ax + k.m11() * ay + k.m21() * az;
            nz = k.m02() * ax + k.m12() * ay + k.m22() * az;
            MemoryUtil.memPutInt(at + 32, pack(nx, ny, nz));
            MemoryUtil.memPutInt(at + 36, ids);
            MemoryUtil.memPutShort(at + 40, item);
        }
        if (!wide) return;
        float u0 = Float.intBitsToFloat(v[4]), u1 = Float.intBitsToFloat(v[12]), u2 = Float.intBitsToFloat(v[20]),
                u3 = Float.intBitsToFloat(v[28]);
        float v0 = Float.intBitsToFloat(v[5]), v1 = Float.intBitsToFloat(v[13]), v2 = Float.intBitsToFloat(v[21]),
                v3 = Float.intBitsToFloat(v[29]);
        float midU = (u0 + u1 + u2 + u3) * 0.25F, midV = (v0 + v1 + v2 + v3) * 0.25F;
        long p1 = p + size, p2 = p1 + size;
        float x0 = MemoryUtil.memGetFloat(p), y0 = MemoryUtil.memGetFloat(p + 4), z0 = MemoryUtil.memGetFloat(p + 8);
        int tangent = FastVertex.tangent(nx, ny, nz, MemoryUtil.memGetFloat(p1) - x0, MemoryUtil.memGetFloat(p1 + 4) - y0,
                MemoryUtil.memGetFloat(p1 + 8) - z0,
                MemoryUtil.memGetFloat(p2) - x0, MemoryUtil.memGetFloat(p2 + 4) - y0, MemoryUtil.memGetFloat(p2 + 8) - z0, u1 - u0, v1 - v0,
                u2 - u0, v2 - v0);
        for (int i = 0; i < 4; i++) {
            long at = p + (long) i * size;
            MemoryUtil.memPutFloat(at + 42, midU);
            MemoryUtil.memPutFloat(at + 46, midV);
            MemoryUtil.memPutInt(at + 50, tangent);
        }
    }

    private static final float NORM = 0.007874016F;

    private static int normal(Matrix3f k, int packed) {
        float x = (byte) packed * NORM, y = (byte) (packed >> 8) * NORM, z = (byte) (packed >> 16) * NORM;
        return pack(k.m00() * x + k.m10() * y + k.m20() * z, k.m01() * x + k.m11() * y + k.m21() * z,
                k.m02() * x + k.m12() * y + k.m22() * z);
    }

    private static int pack(float x, float y, float z) {
        return ((int) (Mth.clamp(z, -1F, 1F) * 127F) & 255) << 16 | ((int) (Mth.clamp(y, -1F, 1F) * 127F) & 255) << 8 | (int) (Mth.clamp(x,
                -1F, 1F) * 127F) & 255;
    }

    /** Colour of the face times the tint of the item. */
    private static int times(int a, int b) {
        if (a == -1) return b;
        if (b == -1) return a;
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8)
            out |= ((int) ((float) (a >> shift & 255) / 255F * ((float) (b >> shift & 255) / 255F) * 255F) & 255) << shift;
        return out;
    }

    private static int brighter(int own, int light) {
        if (own == 0) return light;
        return Math.max(own >> 16 & 255, light >> 16 & 255) << 16 | Math.max(own & 255, light & 255);
    }

    private static boolean usable() {
        return LateWork.on() && RenderSystem.isOnRenderThread();
    }

    /** True when Oculus writes items in the extended format. */
    private static boolean wide() throws Throwable {
        return (boolean) PACK.invokeExact() && (boolean) WIDE.invokeExact();
    }

    static {
        try {
            MethodHandles.Lookup look = MethodHandles.lookup();
            MethodHandle draw = null, hat = null;
            for (Method method : ItemRenderer.class.getDeclaredMethods()) {
                if (!method.getName().equals("renderBakedItemQuads") || method.getParameterCount() != 7) continue;
                method.setAccessible(true);
                draw = look.unreflect(method).asType(MethodType.methodType(void.class, ItemRenderer.class, PoseStack.Pose.class,
                        Object.class,
                        List.class, ItemStack.class, ItemColor.class, int.class, int.class));
            }
            try {
                for (Method method : Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.cosmetics.ChapeuFisica$Malha").getDeclaredMethods()) {
                    if (!method.getName().equals("desenha")) continue;
                    method.setAccessible(true);
                    hat = look.unreflect(method).asType(MethodType.methodType(void.class, Object.class, Object.class, PoseStack.class,
                            VertexConsumer.class, int.class));
                }
            } catch (ClassNotFoundException e) {
                // Without ZenkaiExtra, hat() is never called.
            }
            DRAW = draw;
            HAT = hat;
            NORMAL = look.findVirtual(Class.forName("me.jellysquid.mods.sodium.client.model.quad.ModelQuadView"), "getNormal",
                    MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, BakedQuad.class));
            SHOWN = look.findStatic(Class.forName("me.jellysquid.mods.sodium.client.render.texture.SpriteUtil"), "markSpriteActive",
                    MethodType.methodType(void.class, TextureAtlasSprite.class));
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = api.getMethod("getInstance").invoke(null);
            PACK = look.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
            WIDE = look.findStaticGetter(Class.forName("net.irisshaders.iris.vertices.ImmediateState"),
                    "renderWithExtendedVertexFormat", boolean.class);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
