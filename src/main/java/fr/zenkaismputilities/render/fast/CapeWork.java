package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.wardrobe.Coat;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Cape of a player: its cloth and faces are computed by another core, with the ZenkaiExtra code, then copied into the buffer in their
 * turn. CompatPlugin sets the calls in CapaDesenho, when the classes are the ones that were checked.
 */
public final class CapeWork extends LateWork {
    /** Added to CapaEstado: the current computation on this cape. */
    public interface State {
        CapeWork zenkaismp$cape();

        void zenkaismp$cape(CapeWork work);
    }

    /** Faces of a cape, by layer: the cloth, then the two glows of the celestial cape. */
    public static class Mesh {
        final float[][] at = {new float[24576], new float[0], new float[0]};
        final int[] count = new int[3];

        /** Called by CapaMalha. */
        public void vertice(int layer, float x, float y, float z, float u, float v, float nx, float ny, float nz, float r, float g,
                float b, float a) {
            float[] to = at[layer];
            int n = count[layer];
            if (n + 12 > to.length) to = at[layer] = Arrays.copyOf(to, Math.max(24576, to.length * 2));
            to[n] = x;
            to[n + 1] = y;
            to[n + 2] = z;
            to[n + 3] = u;
            to[n + 4] = v;
            to[n + 5] = nx;
            to[n + 6] = ny;
            to[n + 7] = nz;
            to[n + 8] = r;
            to[n + 9] = g;
            to[n + 10] = b;
            to[n + 11] = a;
            count[layer] = n + 12;
        }
    }

    /** A glow: its faces come from the computation of the cape. */
    private static final class Glow extends LateWork {
        private CapeWork cape;
        private int layer, light, overlay;

        @Override
        protected void compute() {
            cape.help();
            cape.write(sink, layer, light, overlay);
        }

        @Override protected void computed() {}

        @Override
        protected void done() {
            cape.release();
            cape = null;
            GLOWS.push(this);
        }
    }

    private static final String CAPES = "com.nonopichy.yggdrasilremake.client.zenkai.capas.";
    private static final ArrayDeque<CapeWork> SPARE = new ArrayDeque<>();
    private static final ArrayDeque<Glow> GLOWS = new ArrayDeque<>();
    /** CapaMalha has working arrays: one per cape model and per thread. */
    private static final ThreadLocal<Map<Object, Object>> SHAPES = ThreadLocal.withInitial(IdentityHashMap::new);
    private static MethodHandle frame, boxes, mesh, send, model, shape;
    private static MethodHandle newPose, newMesh, trunkOf, boxesOf, baseOf, normalOf, scaleOf, setScale;
    private static boolean broken;
    /** Cape being drawn, from frame() to send(). */
    private static CapeWork next;
    private static int layer;

    private final Object pose;
    private final float[] trunk, body;
    private final Mesh faces;
    private final Matrix4f base = new Matrix4f();
    private final Matrix3f normal = new Matrix3f();
    private Object state, original, output;
    private double x, y, z;
    private float scale, ground, windX, windY, windZ, time;
    private boolean paused, free, glows;
    private long nanos;
    private int detail, light, overlay, users;

    private CapeWork() throws Throwable {
        pose = (Object) newPose.invokeExact();
        trunk = (float[]) trunkOf.invokeExact(pose);
        body = (float[]) boxesOf.invokeExact(pose);
        faces = (Mesh) newMesh.invokeExact();
    }

    /** Replaces estado.quadro(...) in CapaDesenho. */
    public static float[] frame(Object state, Object pose, int detail, double x, double y, double z, float ground, float windX,
            float windY, float windZ,
                                boolean paused, boolean free, long nanos) throws Throwable {
        next = null;
        settle(state);
        Coat.hand(state);
        if (!usable() || !(state instanceof State))
            return (float[]) frame.invokeExact(state, pose, detail, x, y, z, ground, windX, windY, windZ, paused, free, nanos);
        CapeWork work = SPARE.isEmpty() ? new CapeWork() : SPARE.pop();
        work.state = state;
        work.detail = detail;
        work.x = x;
        work.y = y;
        work.z = z;
        work.ground = ground;
        work.windX = windX;
        work.windY = windY;
        work.windZ = windZ;
        work.paused = paused;
        work.free = free;
        work.nanos = nanos;
        System.arraycopy((float[]) trunkOf.invokeExact(pose), 0, work.trunk, 0, work.trunk.length);
        System.arraycopy((float[]) boxesOf.invokeExact(pose), 0, work.body, 0, work.body.length);
        work.base.set((Matrix4f) baseOf.invokeExact(pose));
        work.normal.set((Matrix3f) normalOf.invokeExact(pose));
        work.scale = (float) scaleOf.invokeExact(pose);
        setScale.invokeExact(work.pose, work.scale);
        work.users = 1;
        next = work;
        layer = 0;
        return null;
    }

    /** Replaces malha.colisores(...). */
    public static void boxes(Object shape, float[] body, int count) throws Throwable {
        if (next == null) boxes.invokeExact(shape, body, count);
        else next.original = shape;
    }

    /** Replaces malha.desenhar(...). */
    public static void mesh(Object shape, float[] points, float[] trunk, float time, boolean glows, Object output) throws Throwable {
        if (next == null) {
            mesh.invokeExact(shape, points, trunk, time, glows, output);
            return;
        }
        next.time = time;
        next.glows = glows;
        next.output = output;
    }

    /** Replaces lote.manda(...), called for the cloth then, when there are any, for each glow. */
    public static void send(Object lot, VertexConsumer buffer, Object pose, int light, int overlay) throws Throwable {
        CapeWork work = next;
        if (work == null) {
            LateWork.settle(buffer);
            send.invokeExact(lot, buffer, pose, light, overlay);
            return;
        }
        boolean known = LateWork.targets(buffer);
        int at = layer++;
        if (at == 0) {
            if (!known) {
                // Unknown buffer: everything is done here, as before.
                next = null;
                LateWork.settle(buffer);
                float[] points = (float[]) frame.invokeExact(work.state, work.pose, work.detail, work.x, work.y, work.z, work.ground,
                        work.windX,
                        work.windY, work.windZ, work.paused, work.free, work.nanos);
                boxes.invokeExact(work.original, work.body, 6);
                mesh.invokeExact(work.original, points, work.trunk, work.time, work.glows, work.output);
                send.invokeExact(lot, buffer, pose, light, overlay);
                work.release();
                return;
            }
            work.light = light;
            work.overlay = overlay;
            ((State) work.state).zenkaismp$cape(work);
            work.submit();
            if (!work.glows) next = null;
            return;
        }
        if (at == 2) next = null;
        if (!known) {
            LateWork.settle(buffer);
            work.await();
            work.write(buffer, at, light, overlay);
            return;
        }
        Glow glow = GLOWS.isEmpty() ? new Glow() : GLOWS.pop();
        glow.cape = work;
        glow.layer = at;
        glow.light = light;
        glow.overlay = overlay;
        work.users++;
        glow.submit();
    }

    @Override
    protected void compute() throws Throwable {
        Arrays.fill(faces.count, 0);
        float[] points = (float[]) frame.invokeExact(state, pose, detail, x, y, z, ground, windX, windY, windZ, paused, free, nanos);
        Object kind = (Object) model.invokeExact(state);
        Map<Object, Object> shapes = SHAPES.get();
        Object mine = shapes.get(kind);
        if (mine == null) {
            // After a resource reload, the former models are no longer used.
            if (shapes.size() > 32) shapes.clear();
            shapes.put(kind, mine = (Object) shape.invokeExact(kind));
        }
        boxes.invokeExact(mine, body, 6);
        mesh.invokeExact(mine, points, trunk, time, glows, (Object) faces);
        write(sink, 0, light, overlay);
    }

    /** Same computations as CapaDesenho.Lote.manda. */
    private void write(VertexConsumer to, int layer, int light, int overlay) {
        Sink sink = to instanceof Sink one ? one : null;
        Matrix4f m = base;
        Matrix3f k = normal;
        float[] v = faces.at[layer];
        float e = scale / 16.0F;
        for (int q = 0, n = faces.count[layer]; q + 48 <= n; q += 48) {
            for (int i = q + 36; i >= q; i -= 12) {
                float x = -v[i] * e, y = v[i + 1] * e, z = v[i + 2] * e;
                float nx = -v[i + 5], ny = v[i + 6], nz = v[i + 7];
                float ax = k.m00() * nx + k.m10() * ny + k.m20() * nz;
                float ay = k.m01() * nx + k.m11() * ny + k.m21() * nz;
                float az = k.m02() * nx + k.m12() * ny + k.m22() * nz;
                float l = 1.0F / Math.max(1.0E-6F, (float) Math.sqrt(ax * ax + ay * ay + az * az));
                float px = m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), py = m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                        pz = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
                if (sink == null) {
                    to.vertex(px, py, pz, v[i + 8], v[i + 9], v[i + 10], v[i + 11], v[i + 3], v[i + 4], overlay, light, ax * l,
                            ay * l, az * l);
                    continue;
                }
                int color = (int) (v[i + 8] * 255.0F) & 255 | ((int) (v[i + 9] * 255.0F) & 255) << 8 | ((int) (v[i
                        + 10] * 255.0F) & 255) << 16 | (int) (v[i + 11] * 255.0F) << 24;
                sink.write(px, py, pz, color, v[i + 3], v[i + 4], overlay, light, null, ax * l, ay * l, az * l);
            }
        }
    }

    @Override
    protected void computed() {
        if (((State) state).zenkaismp$cape() == this) ((State) state).zenkaismp$cape(null);
    }

    @Override
    protected void done() {
        release();
    }

    private void release() {
        if (--users > 0) return;
        state = original = output = null;
        SPARE.push(this);
    }

    /** To be called before reading this cape again on the game thread. */
    private static void settle(Object state) {
        if (state instanceof State keeper && keeper.zenkaismp$cape() != null) keeper.zenkaismp$cape().await();
    }

    private static boolean usable() {
        return !broken && LateWork.on() && RenderSystem.isOnRenderThread();
    }

    static {
        try {
            MethodHandles.Lookup look = MethodHandles.lookup();
            Class<?> state = Class.forName(CAPES + "CapaEstado"), pose = Class.forName(CAPES + "CapaPose"),
                    shape = Class.forName(CAPES + "CapaMalha"), kind = Class.forName(CAPES + "CapaModelo");
            Class<?> out = Class.forName(CAPES + "CapaMalha$Saida"), lot = Class.forName(CAPES + "CapaDesenho$Lote");
            frame = look.unreflect(open(method(state, "quadro")))
                    .asType(MethodType.methodType(float[].class, Object.class, Object.class, int.class, double.class, double.class,
                    double.class,
                    float.class, float.class, float.class, float.class, boolean.class, boolean.class, long.class));
            boxes = look.unreflect(open(method(shape, "colisores")))
                    .asType(MethodType.methodType(void.class, Object.class, float[].class, int.class));
            mesh = look.unreflect(open(method(shape, "desenhar")))
                    .asType(MethodType.methodType(void.class, Object.class, float[].class, float[].class, float.class, boolean.class,
                    Object.class));
            send = look.unreflect(open(method(lot, "manda")))
                    .asType(MethodType.methodType(void.class, Object.class, VertexConsumer.class, Object.class, int.class, int.class));
            try {
                model = getter(look, state, "modelo", Object.class);
                CapeWork.shape = look.unreflect(open(method(kind, "malha"))).asType(MethodType.methodType(Object.class, Object.class));
                Constructor<?> made = pose.getDeclaredConstructor();
                newPose = look.unreflectConstructor(open(made)).asType(MethodType.methodType(Object.class));
                trunkOf = getter(look, pose, "tronco", float[].class);
                boxesOf = getter(look, pose, "caixas", float[].class);
                baseOf = getter(look, pose, "base", Matrix4f.class);
                normalOf = getter(look, pose, "normal", Matrix3f.class);
                scaleOf = getter(look, pose, "escala", float.class);
                setScale = look.unreflectSetter(open(pose.getDeclaredField("escala")))
                        .asType(MethodType.methodType(void.class, Object.class, float.class));
                newMesh = look.findConstructor(output(look, out),
                        MethodType.methodType(void.class)).asType(MethodType.methodType(Mesh.class));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                broken = true;
                FastLog.LOG.warn("Fast rendering: capes left to ZenkaiExtra", e);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Mesh, declared as the output CapaMalha expects. */
    private static Class<?> output(MethodHandles.Lookup look, Class<?> type) throws IllegalAccessException {
        String mesh = Mesh.class.getName().replace('.', '/');
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL, "fr/zenkaismputilities/render/fast/CapeWork$Out", null, mesh,
                new String[]{type.getName().replace('.', '/')});
        MethodVisitor init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, mesh, "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(1, 1);
        init.visitEnd();
        writer.visitEnd();
        return look.defineClass(writer.toByteArray());
    }

    private static <T extends AccessibleObject> T open(T member) {
        member.setAccessible(true);
        return member;
    }

    private static MethodHandle getter(MethodHandles.Lookup look, Class<?> type, String name,
            Class<?> value) throws ReflectiveOperationException {
        Field field = open(type.getDeclaredField(name));
        return look.unreflectGetter(field).asType(MethodType.methodType(value, Object.class));
    }

    private static Method method(Class<?> type, String name) throws NoSuchMethodException {
        for (Method method : type.getDeclaredMethods()) if (method.getName().equals(name)) return method;
        throw new NoSuchMethodException(name);
    }
}
