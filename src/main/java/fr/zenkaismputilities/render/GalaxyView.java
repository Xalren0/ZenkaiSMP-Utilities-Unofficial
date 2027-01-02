package fr.zenkaismputilities.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Planets and explosions of the galaxy (ZenkaiExtra) with a shader. They are drawn like the sky, and shaders paint the sky again on top.
 * They are therefore drawn after the shader, separately, then laid only where the sky is visible: players and blocks stay in front.
 */
public final class GalaxyView {
    private GalaxyView() {}

    private static final ResourceLocation GALAXY = new ResourceLocation("zenkaismp", "galaxy");
    private static final List<Consumer<RenderLevelStageEvent>> LATER = new ArrayList<>();
    private static final Matrix4f VIEW = new Matrix4f(), MODEL = new Matrix4f(), PROJECTION = new Matrix4f(),
            EVENT_PROJECTION = new Matrix4f();
    private static final Matrix3f NORMAL = new Matrix3f();
    private static float fogStart, fogEnd;
    private static boolean drawing;
    private static TextureTarget sheet;

    /** False when this drawing must happen right away. */
    public static boolean later(RenderLevelStageEvent event, Consumer<RenderLevelStageEvent> draw) {
        if (drawing || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || !ShaderView.pack()) return false;
        var level = Minecraft.getInstance().level;
        if (level == null || !GALAXY.equals(level.dimension().location())) return false;
        VIEW.set(event.getPoseStack().last().pose());
        NORMAL.set(event.getPoseStack().last().normal());
        MODEL.set(RenderSystem.getModelViewMatrix());
        PROJECTION.set(RenderSystem.getProjectionMatrix());
        EVENT_PROJECTION.set(event.getProjectionMatrix());
        fogStart = RenderSystem.getShaderFogStart();
        fogEnd = RenderSystem.getShaderFogEnd();
        LATER.add(draw);
        return true;
    }

    static void stage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            LATER.clear();
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && !LATER.isEmpty()) {
            draw(event);
            LATER.clear();
        }
    }

    private static void draw(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        var main = mc.getMainRenderTarget();
        if (sheet == null) sheet = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        else if (sheet.width != main.width || sheet.height != main.height) sheet.resize(main.width, main.height, Minecraft.ON_OSX);
        mc.renderBuffers().bufferSource().endBatch();

        // The sheet starts from the finished picture: halos blend with the real sky.
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(true, true, true, true);
        sheet.clear(Minecraft.ON_OSX);
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, sheet.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
                GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_NEAREST);
        sheet.bindWrite(true);

        Matrix4f before = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting order = RenderSystem.getVertexSorting();
        float start = RenderSystem.getShaderFogStart(), end = RenderSystem.getShaderFogEnd();
        var view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.last().pose().set(MODEL);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(PROJECTION, VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        drawing = true;
        try {
            for (Consumer<RenderLevelStageEvent> one : LATER) {
                PoseStack stack = new PoseStack();
                stack.last().pose().set(VIEW);
                stack.last().normal().set(NORMAL);
                one.accept(new RenderLevelStageEvent(RenderLevelStageEvent.Stage.AFTER_SKY, event.getLevelRenderer(),
                        stack, new Matrix4f(EVENT_PROJECTION),
                        event.getRenderTick(), event.getPartialTick(), event.getCamera(), event.getFrustum()));
            }
        } finally {
            drawing = false;
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
            main.bindWrite(true);
            view.last().pose().identity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.DISTANCE_TO_ORIGIN);
            paste();
            view.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(before, order);
        }
    }

    /** At the farthest depth: only passes where nothing else was drawn. */
    private static void paste() {
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GlConst.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.colorMask(true, true, true, false);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, sheet.getColorTextureId());
        var tess = Tesselator.getInstance();
        var buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.vertex(-1, -1, 1).uv(0f, 0f).endVertex();
        buf.vertex(1, -1, 1).uv(1f, 0f).endVertex();
        buf.vertex(1, 1, 1).uv(1f, 1f).endVertex();
        buf.vertex(-1, 1, 1).uv(0f, 1f).endVertex();
        tess.end();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }
}
