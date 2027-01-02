package fr.zenkaismputilities.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * Weapon effect that passes in front of the body. It is not in the outline mask (GlowMask), but its depth hid the body there: a hole,
 * hence a streak of light on the player. Before the mask, the depth of the effect is erased, where the effect is visible.
 */
public final class GlowHoles {
    private GlowHoles() {}

    /** Place of a vertex: x, y, z, u, v. */
    private static final int SIZE = 5, MAX = SIZE * 4 * 20_000;
    private static float[] spots = new float[SIZE * 4 * 64];
    private static int used;
    private static BufferBuilder builder;
    private static VertexBuffer buffer;
    /** Copy of the frame depth, for a mask that usually uses the original. */
    private static TextureTarget copy;
    private static boolean lent;

    /** Prepares the copy, only when there is an effect to erase. */
    public static void lend() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        lent = false;
        if (used == 0 || !main.isStencilEnabled()) return;
        prepare();
        copy.copyDepthFrom(main);
        open(copy);
        lent = true;
    }

    /** Creates the copy. Done on arrival in the world for a player with presets: its creation stops the frame, up to 33 ms in 4K. */
    static void prepare() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (copy == null) copy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        else if (copy.width != main.width || copy.height != main.height) copy.resize(main.width, main.height, Minecraft.ON_OSX);
        if (!copy.isStencilEnabled()) copy.enableStencil();
    }

    public static void giveBack() {
        lent = false;
    }

    public static int depth(RenderTarget main) {
        return lent ? copy.getDepthTextureId() : main.getDepthTextureId();
    }

    /** On each new frame. */
    public static void clear() {
        used = 0;
    }

    public static void add(PoseStack.Pose pose, List<BakedQuad> quads) {
        for (int i = 0, n = quads.size(); i < n; i++) add(pose.pose(), quads.get(i));
    }

    public static void add(Matrix4f m, BakedQuad quad) {
        int[] v = quad.getVertices();
        if (v.length < 32 || used >= MAX) return;
        if (used + SIZE * 4 > spots.length) spots = Arrays.copyOf(spots, spots.length * 2);
        for (int o = 0; o < 32; o += 8) {
            float x = Float.intBitsToFloat(v[o]), y = Float.intBitsToFloat(v[o + 1]), z = Float.intBitsToFloat(v[o + 2]);
            spots[used++] = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
            spots[used++] = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
            spots[used++] = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
            spots[used++] = Float.intBitsToFloat(v[o + 4]);
            spots[used++] = Float.intBitsToFloat(v[o + 5]);
        }
    }

    /** Right after the depth is copied into the mask, before players are drawn there. */
    public static void open(RenderTarget mask) {
        ShaderInstance shader = GameRenderer.getPositionTexShader();
        if (used == 0 || mask == null || shader == null || !mask.isStencilEnabled()) return;
        if (builder == null) {
            builder = new BufferBuilder(4096);
            buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        }
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int i = 0; i < used; i += SIZE) builder.vertex(spots[i], spots[i + 1], spots[i + 2]).uv(spots[i + 3],
                spots[i + 4]).endVertex();
        buffer.bind();
        buffer.upload(builder.end());

        int keep = GL11.glGetInteger(GL11.GL_STENCIL_WRITEMASK);
        boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        mask.bindWrite(false);
        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.colorMask(false, false, false, false);
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(0xFF);
        RenderSystem.clearStencil(0);
        RenderSystem.clear(GL11.GL_STENCIL_BUFFER_BIT, Minecraft.ON_OSX);

        // 1. Spot the effect where it is visible: a wall in front of it stays a wall.
        RenderSystem.depthMask(false);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        GlowMask.closer();
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        buffer.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
        GlowMask.normal();

        // 2. At those places only, push the depth back as far as possible.
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        GL11.glDepthRange(1, 1);
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        buffer.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);

        GL11.glDepthRange(0, 1);
        VertexBuffer.unbind();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
        RenderSystem.stencilMask(keep);
        if (!stencil) GL11.glDisable(GL11.GL_STENCIL_TEST);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableCull();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
    }
}
