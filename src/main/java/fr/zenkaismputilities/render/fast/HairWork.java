package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Hair of a player: its motion and faces are computed by another core, with the DragonMineZ code, then copied into the buffer in their
 * turn. The code comes from the player's jar: a copy in memory, without the additions of other mods, which run before, on the game thread
 * (colours of the strands), or after (height of the halos). CompatPlugin sets the calls in DMZHairLayer, when the classes are the ones
 * that were checked.
 */
public final class HairWork extends LateWork {
    /** Added to HairEntityState: the current computation on this hair. */
    public interface State {
        HairWork zenkaismp$hair();

        void zenkaismp$hair(HairWork work);
    }

    private static final String HAIR = "com.dragonminez.client.render.hair.";
    private static final ThreadLocal<Builder> BUILDERS = ThreadLocal.withInitial(Builder::new);
    private static final ArrayDeque<HairWork> SPARE = new ArrayDeque<>();
    private static MethodHandle simulate, emit, copyEmit, make, present, pose, segments, color;
    private static int strands;
    private static Field measuring;
    private static Map<Object, Object> tops, times;
    private static boolean ready, broken;
    /** Requested motion, waiting for the faces that follow. */
    private static HairWork next;

    private static final class Builder {
        Object mesh;
        HairWork work;
    }

    private Object state;
    private boolean moves, simulated, forceFrom, forceTo, detail;
    private final Matrix4f head = new Matrix4f(), pose4 = new Matrix4f();
    private final Matrix3f normal3 = new Matrix3f();
    private double x, y, z;
    private long nanos;
    private float charge, aura, alpha;
    private int steps, from, to, light, overlay, colorAt, colorCount, player;
    private int[] colors = new int[256];

    private HairWork() {}

    /** Replaces state.simulate(...) in DMZHairLayer. */
    public static void simulate(Object state, Matrix4f head, double x, double y, double z, long nanos, float charge,
            float aura, int steps) throws Throwable {
        drop();
        if (!usable() || !(state instanceof State)) {
            simulate.invokeExact(state, head, x, y, z, nanos, charge, aura, steps);
            return;
        }
        settle(state);
        HairWork work = SPARE.isEmpty() ? new HairWork() : SPARE.pop();
        work.state = state;
        work.moves = true;
        work.head.set(head);
        work.x = x;
        work.y = y;
        work.z = z;
        work.nanos = nanos;
        work.charge = charge;
        work.aura = aura;
        work.steps = steps;
        next = work;
    }

    /** Replaces meshBuilder.emit(...) in DMZHairLayer. */
    public static void emit(Object mesh, VertexConsumer buffer, Matrix4f pose4, Matrix3f normal3, Object state, boolean simulated, int from,
            int to, boolean forceFrom,
                            boolean forceTo, int light, int overlay, float alpha, boolean detail, Object highlight, Object visibility,
                            Object recorder) throws Throwable {
        HairWork work = next;
        if (work != null && work.state != state) {
            drop();
            work = null;
        }
        if (highlight != null || visibility != null || recorder != null || !usable()
                || !(state instanceof State keeper) || !LateWork.targets(buffer)) {
            drop();
            settle(state);
            LateWork.settle(buffer);
            emit.invokeExact(mesh, buffer, pose4, normal3, state, simulated, from, to, forceFrom, forceTo, light, overlay, alpha, detail,
                    highlight, visibility, recorder);
            return;
        }
        next = null;
        if (work == null) {
            settle(state);
            work = SPARE.isEmpty() ? new HairWork() : SPARE.pop();
            work.state = state;
            work.moves = false;
        }
        work.pose4.set(pose4);
        work.normal3.set(normal3);
        work.simulated = simulated;
        work.from = from;
        work.to = to;
        work.forceFrom = forceFrom;
        work.forceTo = forceTo;
        work.light = light;
        work.overlay = overlay;
        work.alpha = alpha;
        work.detail = detail;
        work.player = measuring == null ? -1 : measuring.getInt(null);
        work.colors(mesh);
        keeper.zenkaismp$hair(work);
        work.submit();
    }

    /** Colour of each segment, requested here: ZenkaiExtra changes it depending on the player being drawn. */
    private void colors(Object mesh) throws Throwable {
        colorAt = 0;
        int n = 0;
        for (int flat = 0; flat < strands; flat++) {
            if (!(boolean) HairWork.present.invokeExact(state, flat)) continue;
            Object strand = (Object) HairWork.pose.invokeExact(state, flat);
            int count = (int) HairWork.segments.invokeExact(strand);
            if (colors.length < n + count) colors = Arrays.copyOf(colors, (n + count) * 2);
            for (int k = 0; k < count; k++) colors[n++] = (int) color.invokeExact(mesh, strand, k, from, to, forceFrom, forceTo);
        }
        colorCount = n;
    }

    @Override
    protected void compute() throws Throwable {
        if (moves) {
            simulate.invokeExact(state, head, x, y, z, nanos, charge, aura, steps);
            moves = false;
        }
        Builder builder = BUILDERS.get();
        if (builder.mesh == null) builder.mesh = (Object) make.invokeExact();
        builder.work = this;
        colorAt = 0;
        try {
            copyEmit.invokeExact(builder.mesh, (VertexConsumer) sink, pose4, normal3, state, simulated, from, to, forceFrom, forceTo, light,
                    overlay, alpha, detail,
                    (Object) null, (Object) null, (Object) null);
        } finally {
            builder.work = null;
        }
        if (colorAt != colorCount) throw new IllegalStateException("hair colours");
    }

    /** Called by the copy, in place of strand.resolveColor(...). */
    public static int color(Object strand, int segment, int from, int to, boolean forceFrom, boolean forceTo) {
        HairWork work = BUILDERS.get().work;
        return work.colors[work.colorAt++];
    }

    @Override
    protected void computed() {
        if (((State) state).zenkaismp$hair() == this) ((State) state).zenkaismp$hair(null);
        if (player >= 0 && sink.top > Float.NEGATIVE_INFINITY) {
            tops.put(player, sink.top);
            times.put(player, new long[]{System.currentTimeMillis()});
        }
    }

    @Override
    protected void done() {
        state = null;
        SPARE.push(this);
    }

    /** To be called before reading or changing this hair on the game thread. */
    public static void settle(Object state) {
        if (state instanceof State keeper && keeper.zenkaismp$hair() != null) keeper.zenkaismp$hair().await();
    }

    /** A motion left without faces: it is done here, as before. */
    private static void drop() throws Throwable {
        HairWork work = next;
        if (work == null) return;
        next = null;
        simulate.invokeExact(work.state, work.head, work.x, work.y, work.z, work.nanos, work.charge, work.aura, work.steps);
        work.done();
    }

    private static boolean usable() {
        if (!ready) {
            ready = true;
            try {
                prepare();
            } catch (Throwable e) {
                broken = true;
                FastLog.LOG.warn("Fast rendering: hair left to DragonMineZ", e);
            }
        }
        return !broken && LateWork.on() && RenderSystem.isOnRenderThread();
    }

    static {
        try {
            MethodHandles.Lookup look = MethodHandles.publicLookup();
            Class<?> state = Class.forName(HAIR + "HairEntityState"), mesh = Class.forName(HAIR + "HairMeshBuilder");
            simulate = look.unreflect(find(state, "simulate"))
                    .asType(MethodType.methodType(void.class, Object.class, Matrix4f.class, double.class, double.class, double.class,
                    long.class, float.class, float.class, int.class));
            emit = look.unreflect(find(mesh, "emit")).asType(emitType());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static MethodType emitType() {
        return MethodType.methodType(void.class, Object.class, VertexConsumer.class, Matrix4f.class, Matrix3f.class, Object.class,
                boolean.class, int.class, int.class,
                boolean.class, boolean.class, int.class, int.class, float.class, boolean.class, Object.class, Object.class, Object.class);
    }

    private static Method find(Class<?> type, String name) throws NoSuchMethodException {
        for (Method method : type.getMethods()) if (method.getName().equals(name)) return method;
        throw new NoSuchMethodException(name);
    }

    private static void prepare() throws Throwable {
        MethodHandles.Lookup look = MethodHandles.publicLookup();
        Class<?> state = Class.forName(HAIR + "HairEntityState"), mesh = Class.forName(HAIR + "HairMeshBuilder"),
                strand = Class.forName("com.dragonminez.common.hair.StrandPose");
        strands = state.getField("STRAND_COUNT").getInt(null);
        present = look.unreflect(find(state, "isPresent")).asType(MethodType.methodType(boolean.class, Object.class, int.class));
        pose = look.unreflect(find(state, "pose")).asType(MethodType.methodType(Object.class, Object.class, int.class));
        segments = look.findGetter(strand, "segments", int.class).asType(MethodType.methodType(int.class, Object.class));

        ClassNode node = new ClassNode();
        try (InputStream in = mesh.getResourceAsStream("HairMeshBuilder.class")) {
            new ClassReader(in).accept(node, 0);
        }
        MethodType colorType = MethodType.methodType(int.class, Object.class, Object.class, int.class, int.class, int.class,
                boolean.class, boolean.class);
        color = MethodHandles.dropArguments(look.unreflect(find(strand, "resolveColor")).asType(colorType.dropParameterTypes(0, 1)), 0,
                Object.class);
        // What other mods added to this class: the colours and the measurement of the halos are known. Anything else, and nothing is
        // touched.
        for (Method method : mesh.getDeclaredMethods()) {
            String name = method.getName();
            if (node.methods.stream().anyMatch(m -> m.name.equals(name)) || name.contains("zenkaismp$")
                    || name.endsWith("zenkai$haloMeasureVertex"))
                continue;
            if (!name.endsWith("zenkai$segmentoVerde")) throw new IllegalStateException("unknown addition: " + name);
            method.setAccessible(true);
            color = MethodHandles.lookup().unreflect(method).asType(colorType);
        }
        halos();
        Class<?> made = MethodHandles.lookup().defineClass(rewrite(node));
        make = look.findConstructor(made, MethodType.methodType(void.class)).asType(MethodType.methodType(Object.class));
        copyEmit = look.unreflect(find(made, "emit")).asType(emitType());
    }

    /** Measurement of the halos by ZenkaiExtra, when it is there. */
    private static void halos() throws ReflectiveOperationException {
        try {
            Class<?> halo = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.halloween.HaloMeasure");
            Field all = halo.getDeclaredField("TOP"), last = halo.getDeclaredField("LAST"), now = halo.getDeclaredField("measuring");
            all.setAccessible(true);
            last.setAccessible(true);
            now.setAccessible(true);
            tops = map(all);
            times = map(last);
            measuring = now;
        } catch (ClassNotFoundException e) {
            // Without ZenkaiExtra, there is no halo to place.
        }
    }

    /** Copy of the hair code of DragonMineZ that hands its corners over to our buffer. Any surprise: exception, original drawing. */
    private static byte[] rewrite(ClassNode node) {
        String me = "fr/zenkaismputilities/render/fast/HairWork", old = node.name, copy = me + "$Copy",
                sinkType = "fr/zenkaismputilities/render/fast/LateWork$Sink";
        ClassNode out = new ClassNode();
        node.innerClasses.clear();
        node.nestHostClass = null;
        node.nestMembers = null;
        node.accept(new ClassRemapper(out, new SimpleRemapper(old, copy)));
        int changed = 0;
        for (MethodNode method : out.methods) {
            for (AbstractInsnNode at : method.instructions.toArray()) {
                if (at instanceof MethodInsnNode call && call.name.equals("resolveColor")) {
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, me, "color",
                            "(Ljava/lang/Object;IIIZZ)I", false));
                    changed++;
                }
            }
            if (!method.name.equals("vertex")) continue;
            InsnList code = new InsnList();
            field(code, copy, "buffer", "Lcom/mojang/blaze3d/vertex/VertexConsumer;");
            code.add(new TypeInsnNode(Opcodes.CHECKCAST, sinkType));
            field(code, copy, "pose", "Lorg/joml/Matrix4f;");
            field(code, copy, "normalMatrix", "Lorg/joml/Matrix3f;");
            code.add(new VarInsnNode(Opcodes.ALOAD, 1));
            code.add(new VarInsnNode(Opcodes.FLOAD, 2));
            code.add(new VarInsnNode(Opcodes.FLOAD, 3));
            field(code, copy, "rgb", "[F");
            field(code, copy, "alpha", "F");
            field(code, copy, "overlay", "I");
            field(code, copy, "light", "I");
            field(code, copy, "normal", "Lorg/joml/Vector3f;");
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, sinkType, "put",
                    "(Lorg/joml/Matrix4f;Lorg/joml/Matrix3f;Lorg/joml/Vector3f;FF[FFIILorg/joml/Vector3f;)V", false));
            code.add(new InsnNode(Opcodes.RETURN));
            method.instructions = code;
            method.tryCatchBlocks.clear();
            if (method.localVariables != null) method.localVariables.clear();
            method.maxStack = 12;
            changed += 10;
        }
        if (changed != 11) throw new IllegalStateException("unexpected hair code");
        ClassWriter writer = new ClassWriter(0);
        out.accept(writer);
        return writer.toByteArray();
    }

    private static void field(InsnList code, String owner, String name, String type) {
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, owner, name, type));
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> map(Field field) throws IllegalAccessException {
        return (Map<Object, Object>) field.get(null);
    }
}
