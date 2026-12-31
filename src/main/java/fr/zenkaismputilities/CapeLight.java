package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultedVertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Effets de /profile, effets des boss et lumière des capes (ZenkaiExtra) avec un shader. Certains, comme Photon, coupent la transparence des objets :
 * les parties vides des ailes devenaient de grands carrés noirs, et le halo d'un boss un bloc opaque. Ils sont gardés puis dessinés
 * après le shader, avec leur vraie transparence.
 */
public final class CapeLight {
    private CapeLight() {}

    private static final Map<RenderType, Points> LATER = new LinkedHashMap<>();
    private static final Matrix4f PROJECTION = new Matrix4f();
    /** Vrai pendant le dessin du monde seulement : les menus gardent le dessin normal. */
    private static boolean world;
    /** Dessin des effets de /profile de l'image en cours, ou null. */
    private static Consumer<RenderLevelStageEvent> effects;
    /** Même chose pour les effets des boss : ils ont leur propre moment de l'image et le vérifient. */
    private static Consumer<RenderLevelStageEvent> bosses;
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix3f NORMAL = new Matrix3f();

    static void stage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            for (Points one : LATER.values()) one.size = 0;
            effects = bosses = null;
            world = ShaderView.pack();
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            PROJECTION.set(event.getProjectionMatrix());
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            boolean draw = world;
            world = false;
            if (draw) draw(event);
            effects = bosses = null;
        }
    }

    /** Faux si ce dessin doit se faire tout de suite. */
    public static boolean later(RenderLevelStageEvent event, Consumer<RenderLevelStageEvent> draw) {
        if (!world) return false;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) bosses = draw;
        else effects = draw;
        VIEW.set(event.getPoseStack().last().pose());
        NORMAL.set(event.getPoseStack().last().normal());
        return true;
    }

    public static VertexConsumer buffer(MultiBufferSource source, RenderType type) {
        if (!world || !type.toString().contains("capa_luz")) return source.getBuffer(type);
        return LATER.computeIfAbsent(type, t -> new Points());
    }

    /**
     * Roue de Mahoraga : des milliers de faces sans épaisseur, dont GeckoLib retourne la direction. Un shader les éclaire donc au hasard, alors
     * que la roue brille toute seule. Elle est dessinée après lui, comme sans shader.
     */
    public static MultiBufferSource halo(String id, MultiBufferSource source) {
        halo = world && id != null && id.startsWith("mahoraga_halo") ? new Halo(id) : null;
        return halo == null ? source : halo;
    }

    /**
     * Sans tampon donné, GeckoLib ignore la source reçue et prend celle du jeu : la roue passait donc quand même par le shader.
     * null : dessin normal.
     */
    public static VertexConsumer haloBuffer() {
        return halo == null ? null : halo.getBuffer(RenderType.entityCutoutNoCull(halo.texture()));
    }

    private static Halo halo;

    private record Halo(ResourceLocation texture) implements MultiBufferSource {
        Halo(String id) {
            this(new ResourceLocation("zenkaismp", "textures/entity/halloween/" + id + ".png"));
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return LATER.computeIfAbsent(type, t -> new Points());
        }
    }

    private static void draw(RenderLevelStageEvent event) {
        boolean any = effects != null || bosses != null;
        for (Points one : LATER.values()) any |= one.size > 0;
        if (!any) return;
        last(source -> {
            LATER.forEach((type, points) -> {
                if (points.size == 0) return;
                points.replay(source.getBuffer(type));
                source.endBatch(type);
            });
            if (effects != null) replay(effects, RenderLevelStageEvent.Stage.AFTER_ENTITIES, event);
            if (bosses != null) replay(bosses, RenderLevelStageEvent.Stage.AFTER_PARTICLES, event);
        });
    }

    /** Dessine à la fin de l'image, par-dessus le monde fini, avec la projection du monde. */
    static void last(Consumer<MultiBufferSource.BufferSource> work) {
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        Matrix4f before = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting order = RenderSystem.getVertexSorting();
        var view = RenderSystem.getModelViewStack();
        source.endBatch();
        mc.getMainRenderTarget().bindWrite(false);
        view.pushPose();
        view.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(PROJECTION, VertexSorting.DISTANCE_TO_ORIGIN);
        try {
            work.accept(source);
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(before, order);
            // Nos dessins l'ont coupé ; les suivants le supposent actif.
            RenderSystem.enableDepthTest();
        }
    }

    private static void replay(Consumer<RenderLevelStageEvent> effect, RenderLevelStageEvent.Stage stage, RenderLevelStageEvent event) {
        PoseStack stack = new PoseStack();
        stack.last().pose().set(VIEW);
        stack.last().normal().set(NORMAL);
        effect.accept(new RenderLevelStageEvent(stage, event.getLevelRenderer(), stack, new Matrix4f(PROJECTION),
                event.getRenderTick(), event.getPartialTick(), event.getCamera(), event.getFrustum()));
    }

    /** Points gardés tels quels jusqu'à la fin de l'image. */
    private static final class Points extends DefaultedVertexConsumer {
        private static final int STEP = 14;
        private float[] at = new float[STEP * 1024];
        private int size;

        @Override
        public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            if (size + STEP > at.length) at = Arrays.copyOf(at, at.length * 2);
            float[] to = at;
            int i = size;
            to[i] = x; to[i + 1] = y; to[i + 2] = z;
            to[i + 3] = r; to[i + 4] = g; to[i + 5] = b; to[i + 6] = a;
            to[i + 7] = u; to[i + 8] = v;
            to[i + 9] = Float.intBitsToFloat(overlay); to[i + 10] = Float.intBitsToFloat(light);
            to[i + 11] = nx; to[i + 12] = ny; to[i + 13] = nz;
            size += STEP;
        }

        private void replay(VertexConsumer to) {
            float[] f = at;
            for (int i = 0; i < size; i += STEP)
                to.vertex(f[i], f[i + 1], f[i + 2], f[i + 3], f[i + 4], f[i + 5], f[i + 6], f[i + 7], f[i + 8],
                        Float.floatToRawIntBits(f[i + 9]), Float.floatToRawIntBits(f[i + 10]), f[i + 11], f[i + 12], f[i + 13]);
        }

        // La cape n'envoie que des points complets.
        @Override public VertexConsumer vertex(double x, double y, double z) { return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
    }
}
