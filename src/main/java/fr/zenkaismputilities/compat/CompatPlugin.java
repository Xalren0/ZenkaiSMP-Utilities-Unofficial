package fr.zenkaismputilities.compat;

import fr.zenkaismputilities.render.fast.FastLog;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/**
 * The rendering accelerations redo exactly the work of another mod. They are therefore only enabled when its code is the one that was
 * checked; after an update of that mod, the game keeps the original rendering.
 */
public final class CompatPlugin implements IMixinConfigPlugin {
    private static final String IRIS = "net/irisshaders/iris/";
    private static final String[][] VERTEX = {
            {IRIS + "mixin/vertices/MixinBufferBuilder", "58890b6df3fa1a09"}, {IRIS + "vertices/NormalHelper", "6498b57b67bda021"},
            {IRIS + "vertices/NormI8", "d865bfd0c3bbc096"},
            {IRIS + "vertices/BufferBuilderPolygonView", "3faa535e0b12cbd4"}, {IRIS + "vertices/IrisVertexFormats", "7a943aa67f67f2ba"}};
    private static final String[][] SORT = {
            {"de/odysseus/ithaka/digraph/util/fas/SimpleFeedbackArcSetProvider", "39ae004f99785e45"},
            {"de/odysseus/ithaka/digraph/MapDigraph", "cd8798c64bb4325f"},
            {"de/odysseus/ithaka/digraph/Digraphs", "1edfec18f5f01807"}};
    private static final String GECKO = "software/bernie/geckolib/";
    private static final String[][] CUBES = {
            {GECKO + "renderer/GeoRenderer", "85209ec2512da177"}, {GECKO + "util/RenderUtils", "043306fb76659186"},
            {GECKO + "cache/object/GeoCube", "7420863a054d32a8"},
            {GECKO + "cache/object/GeoQuad", "3499ea6e8020732a"}, {GECKO + "cache/object/GeoVertex", "7ccf5f634a86fff4"}};
    private static final String[][] MASK = {{"com/dragonminez/client/render/shader/TransformationMaskVertexConsumer", "f2067fadbb30b71e"}};
    private static final String ANGEL = "com/nonopichy/yggdrasilremake/client/zenkai/aura/angel/";
    private static final String[][] SHADE = {{ANGEL + "CapturaAngel", "1af74a77d2c0a3e7"}, {ANGEL + "CapturaAngel$Chapado", "f789f7c3b47427fa"},
            {ANGEL + "ComposicaoAura", "c0f6d09e46ed58ec"}};
    private static final String STRANDS = "com/dragonminez/client/render/";
    private static final String[][] LOCKS = {
            {STRANDS + "layer/DMZHairLayer", "dca72fd59376b00e"}, {STRANDS + "hair/HairMeshBuilder", "ed37e06dab0acd0a"},
            {STRANDS + "hair/HairEntityState", "6b67bb5a53c3e752"},
            {"com/dragonminez/common/hair/StrandPose", "ee6ee70c34466923"}};
    private static final String CAPES = "com/nonopichy/yggdrasilremake/client/zenkai/capas/";
    private static final String[][] CLOTH = {
            {CAPES + "CapaDesenho", "7c8bb4b862a5b28c"}, {CAPES + "CapaDesenho$Lote", "080fc4a1a0ddf2ba"}, {CAPES + "CapaEstado", "788a791b3b94854b"},
            {CAPES + "CapaFisica", "9c7ac22494aed2ae"}, {CAPES + "CapaMalha", "18b7b67ef889b9e6"}, {CAPES + "CapaModelo", "e72210e361425731"},
            {CAPES + "CapaPose", "fda7924a6cfe0bcf"}};
    private static final String[][] SKIN = {{"com/dragonminez/client/util/SkinGathererProvider", "8621310ab61628ac"}};
    private static final String BY = "me/jellysquid/mods/sodium/client/util/sorting/";
    private static final String[][] DEPTH = {{BY + "MergeSort", "cde522113e617290"}, {BY + "InsertionSort", "c6d26675cf936341"}};
    private static final String[][] ORDER = {{BY + "VertexSorters$AbstractVertexSorter", "9e21290a350f096f"},
            {BY + "VertexSorters$SortByDistance", "0fff559631926b69"},
            {"me/jellysquid/mods/sodium/mixin/features/render/immediate/buffer_builder/sorting/BufferBuilderMixin", "93fc870e0f4722d4"}};
    private static final String EMB = "me/jellysquid/mods/sodium/", API = "net/caffeinemc/mods/sodium/api/", OCU = IRIS + "compat/sodium/";
    private static final String[][] ITEMS = {
            {EMB + "mixin/features/render/model/item/ItemRendererMixin", "326548cc82bf1e13"},
            {EMB + "client/render/immediate/model/BakedModelEncoder", "5cefd98eb600d5cc"},
            {EMB + "client/model/quad/ModelQuadView", "27e4fac38d4ccaaa"}, {EMB + "client/util/ModelQuadUtil", "a0cc85350215250e"},
            {EMB + "mixin/core/model/quad/BakedQuadMixin", "0eabb80f3066aa68"},
            {API + "math/MatrixHelper", "132424300c8efa6d"}, {API + "util/NormI8", "42330c0d3d45b194"}, {API + "util/ColorARGB", "7cbeff838711018b"},
            {API + "vertex/format/common/ModelVertex", "0d8f5dcbb2072273"},
            {OCU + "impl/vertex_format/entity_xhfp/EntityVertex", "5f0877e4ed9a4a32"},
            {OCU + "mixin/vertex_format/entity/MixinModelVertex", "3acd27c2e64643b4"}};
    private static final String HATS = "com/nonopichy/yggdrasilremake/client/zenkai/cosmetics/ChapeuFisica";
    private static final String[][] HAT = {{HATS, "b951af7d8db60c6d"}, {HATS + "$Malha", "a04f77c439071bc2"}};
    private static final String[][] PLAYER = {{STRANDS + "DMZPlayerRenderer", "2afb473f3997b160"}};
    private static final List<String> HAIR = List.of("(Lorg/joml/Matrix4f;FFF)", "(FFFF)", "(FF)", "(I)", "(I)", "(Lorg/joml/Matrix3f;FFF)", "()");

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1);
        boolean known = switch (name) {
            case "FastVertexMixin" -> same(VERTEX);
            case "LayerSortMixin" -> same(SORT);
            case "CrowdBufferMixin", "CrowdBoneMixin", "CrowdCubesMixin", "CrowdWorldMixin" -> same(CUBES);
            case "MaskMixin" -> same(MASK);
            case "AngelPaintMixin", "AngelPenMixin" -> same(SHADE);
            case "HairLayerMixin", "HairStateMixin" -> same(LOCKS) && same(CUBES);
            case "CapeDrawMixin", "CapeStateMixin" -> same(CLOTH) && same(CUBES);
            case "SkinFilesMixin" -> same(SKIN);
            case "DepthSortMixin" -> same(DEPTH);
            case "QuadSortMixin" -> same(ORDER) && same(DEPTH) && same(VERTEX) && same(CUBES);
            case "ItemDrawMixin" -> same(ITEMS) && same(VERTEX) && same(CUBES);
            case "HatDrawMixin" -> same(HAT) && same(ITEMS) && same(VERTEX) && same(CUBES);
            case "AuraCrowdMixin" -> same(PLAYER);
            case "HairMixin" -> hair(target);
            default -> true;
        };
        if (name.equals("FastVertexMixin") || name.equals("LayerSortMixin") || name.equals("AuraCrowdMixin") || name.equals("HairMixin")
                || name.equals("CrowdCubesMixin") || name.equals("MaskMixin") || name.equals("AngelPenMixin") || name.equals("HairLayerMixin")
                || name.equals("CapeDrawMixin") || name.equals("ItemDrawMixin") || name.equals("QuadSortMixin") || name.equals("HatDrawMixin"))
            FastLog.LOG.info("Fast rendering, {}: {}", name, known ? "on" : "off (mod missing or different)");
        return known;
    }

    private static boolean same(String[][] files) {
        try {
            for (String[] file : files) {
                try (InputStream in = MixinService.getService().getResourceAsStream(file[0] + ".class")) {
                    if (in == null) return false;
                    byte[] sum = MessageDigest.getInstance("SHA-256").digest(in.readAllBytes());
                    if (!HexFormat.of().formatHex(sum, 0, 8).equals(file[1])) return false;
                }
            }
            return true;
        } catch (Exception | LinkageError e) {
            return false;
        }
    }

    private static boolean hair(String target) {
        try {
            ClassNode node = new ClassNode();
            try (InputStream in = MixinService.getService().getResourceAsStream(target.replace('.', '/') + ".class")) {
                if (in == null) return false;
                new ClassReader(in).accept(node, ClassReader.SKIP_DEBUG);
            }
            List<String> calls = new ArrayList<>();
            int methods = 0;
            for (MethodNode method : node.methods) {
                if (!method.name.equals("vertex")) continue;
                methods++;
                for (AbstractInsnNode at : method.instructions)
                    if (at instanceof MethodInsnNode call && call.owner.equals("com/mojang/blaze3d/vertex/VertexConsumer"))
                        calls.add(call.desc.substring(0, call.desc.indexOf(')') + 1));
            }
            return methods == 1 && calls.equals(HAIR);
        } catch (Exception | LinkageError e) {
            return false;
        }
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    /** renderCubesOfBone: `bone.isHidden()` becomes `FastCubes.done(bone, this, every argument)`. */
    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (mixin.endsWith(".SpareStatsMixin")) spare(node);
        if (mixin.endsWith(".DepthOrderMixin"))
            for (MethodNode method : node.methods)
                if (method.desc.equals("(Lcom/mojang/blaze3d/vertex/VertexSorting$DistanceFunction;)Lcom/mojang/blaze3d/vertex/VertexSorting;"))
                    for (AbstractInsnNode at : method.instructions.toArray()) {
                        if (at.getOpcode() != Opcodes.ARETURN) continue;
                        method.instructions.insertBefore(at, new VarInsnNode(Opcodes.ALOAD, 0));
                        method.instructions.insertBefore(at,
                                new MethodInsnNode(Opcodes.INVOKESTATIC, "fr/zenkaismputilities/render/fast/DepthSort", "over",
                                "(Lcom/mojang/blaze3d/vertex/VertexSorting;Lcom/mojang/blaze3d/vertex/VertexSorting$DistanceFunction;)Lcom/mojang/blaze3d/vertex/VertexSorting;", false));
                        method.maxStack = Math.max(method.maxStack, 2);
                    }
        if (mixin.endsWith(".StackMixin"))
            for (MethodNode method : node.methods)
                for (AbstractInsnNode at : method.instructions.toArray())
                    if (at instanceof MethodInsnNode call && call.owner.equals("org/lwjgl/system/MemoryStack")
                    && call.name.equals("stackPush"))
                        method.instructions.set(call,
                        new MethodInsnNode(Opcodes.INVOKESTATIC, "fr/zenkaismputilities/render/fast/FastStack", "push", call.desc, false));
        if (mixin.endsWith(".HairLayerMixin")) {
            call(node, STRANDS + "hair/HairEntityState", "simulate", "HairWork", "simulate", "(Ljava/lang/Object;Lorg/joml/Matrix4f;DDDJFFI)V");
            call(node, STRANDS + "hair/HairMeshBuilder", "emit", "HairWork", "emit",
                    "(Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lorg/joml/Matrix4f;Lorg/joml/Matrix3f;Ljava/lang/Object;ZIIZZIIFZ"
                    + "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V");
        }
        if (mixin.endsWith(".CapeDrawMixin")) {
            call(node, CAPES + "CapaEstado", "quadro", "CapeWork", "frame", "(Ljava/lang/Object;Ljava/lang/Object;IDDDFFFFZZJ)[F");
            call(node, CAPES + "CapaMalha", "colisores", "CapeWork", "boxes", "(Ljava/lang/Object;[FI)V");
            call(node, CAPES + "CapaMalha", "desenhar", "CapeWork", "mesh", "(Ljava/lang/Object;[F[FFZLjava/lang/Object;)V");
            call(node, CAPES + "CapaDesenho$Lote", "manda", "CapeWork", "send",
                    "(Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/VertexConsumer;Ljava/lang/Object;II)V");
        }
        if (mixin.endsWith(".ItemDrawMixin"))
            call(node, target.replace('.', '/'), "renderBakedItemQuads", "ItemWork", "draw",
                "(Lnet/minecraft/client/renderer/entity/ItemRenderer;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"
                + "Ljava/lang/Object;Ljava/util/List;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/client/color/item/ItemColor;II)V");
        if (mixin.endsWith(".HatDrawMixin"))
            call(node, HATS + "$Malha", "desenha", "ItemWork", "hat", "(Ljava/lang/Object;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;"
                + "Lcom/mojang/blaze3d/vertex/VertexConsumer;I)V");
        if (!mixin.endsWith(".CrowdCubesMixin")) return;
        for (MethodNode method : node.methods) {
            if (!method.name.equals("renderCubesOfBone")) continue;
            for (AbstractInsnNode at : method.instructions.toArray()) {
                if (!(at instanceof MethodInsnNode call) || !call.name.equals("isHidden")) continue;
                InsnList add = new InsnList();
                int[][] load = {{Opcodes.ALOAD, 0}, {Opcodes.ALOAD, 1}, {Opcodes.ALOAD, 3}, {Opcodes.ILOAD, 4}, {Opcodes.ILOAD, 5},
                        {Opcodes.FLOAD, 6}, {Opcodes.FLOAD, 7}, {Opcodes.FLOAD, 8}, {Opcodes.FLOAD, 9}};
                for (int[] one : load) add.add(new VarInsnNode(one[0], one[1]));
                method.instructions.insertBefore(call, add);
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, "fr/zenkaismputilities/render/fast/FastCubes", "done",
                        "(Ljava/lang/Object;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)Z", false));
                method.maxStack = Math.max(method.maxStack, 12);
            }
        }
    }

    /** The call goes through our class, which receives the object and the same arguments. */
    private static void call(ClassNode node, String owner, String name, String ours, String as, String desc) {
        for (MethodNode method : node.methods)
            for (AbstractInsnNode at : method.instructions.toArray())
                if (at instanceof MethodInsnNode call && call.name.equals(name) && call.owner.equals(owner))
                    method.instructions.set(call,
                    new MethodInsnNode(Opcodes.INVOKESTATIC, "fr/zenkaismputilities/render/fast/" + ours, as, desc, false));
    }

    /** {@code optional.orElse(new StatsData(player))} becomes {@code SpareStats.or(optional, player)}. */
    private static void spare(ClassNode node) {
        String stats = "com/dragonminez/common/stats/StatsData";
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode at : method.instructions.toArray()) {
                if (!(at instanceof MethodInsnNode init) || !init.name.equals("<init>") || !init.owner.equals(stats)
                        || !init.desc.equals("(Lnet/minecraft/world/entity/player/Player;)V")) continue;
                AbstractInsnNode player = init.getPrevious(), copy = player == null ? null : player.getPrevious(),
                        fresh = copy == null ? null : copy.getPrevious();
                if (fresh == null || player.getOpcode() != Opcodes.ALOAD || copy.getOpcode() != Opcodes.DUP
                        || fresh.getOpcode() != Opcodes.NEW)
                    continue;
                if (!(init.getNext() instanceof MethodInsnNode or) || !or.owner.equals("net/minecraftforge/common/util/LazyOptional")
                        || !or.name.equals("orElse")) continue;
                method.instructions.remove(fresh);
                method.instructions.remove(copy);
                method.instructions.remove(init);
                method.instructions.set(or, new MethodInsnNode(Opcodes.INVOKESTATIC, "fr/zenkaismputilities/render/fast/SpareStats", "or",
                        "(Lnet/minecraftforge/common/util/LazyOptional;Lnet/minecraft/world/entity/player/Player;)Ljava/lang/Object;", false));
            }
        }
    }
}
