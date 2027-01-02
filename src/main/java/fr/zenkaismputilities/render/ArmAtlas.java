package fr.zenkaismputilities.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Arm of a Hakaishin in first person. DragonMineZ draws nothing there for this race, whose pictures have their arms elsewhere than a
 * Minecraft skin: only the outfit could be seen. Each side of the arm is sent to the right place of the picture.
 */
public final class ArmAtlas implements VertexConsumer {
    private static final ArmAtlas ONE = new ArmAtlas();
    private static final int CORNERS = 4, VALUES = 14, U = 7, V = 8;
    /** Size in pixels of a Minecraft skin, then of the picture of the race. */
    private static final float SKIN = 64, WIDE = 128, TALL = 64;

    private VertexConsumer to;
    private final float[][] quad = new float[CORNERS][VALUES];
    private int overlay, light, at;

    private static final int LAYERS = 3;
    private static final String[] COLORS = {"getRgbBodyColor", "getRgbBodyColor2", "getRgbBodyColor3"};
    /** Male then female, each with its two bodies. */
    private static final ResourceLocation[][] SKINS = new ResourceLocation[4][LAYERS];
    private static boolean broken;

    static {
        for (int kind = 0; kind < SKINS.length; kind++) for (int layer = 0; layer < LAYERS; layer++)
            SKINS[kind][layer] = new ResourceLocation("dragonminez", "textures/entity/races/hakaishin/hakaishin_" + (kind < 2 ? "male_" : "female_")
                    + kind % 2 + "_layer" + (layer + 1) + ".png");
    }

    private ArmAtlas() {}

    /** The three layers of the skin, each in its color. An error stops it for good: the hand stays as DragonMineZ draws it. */
    public static void draw(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, ModelPart arm) {
        if (broken) return;
        try {
            Object sheet = Reflect.call(Reflect.stats(player), "getCharacter");
            if (sheet == null || !"hakaishin".equalsIgnoreCase((String) Reflect.call(sheet, "getRaceName"))) return;
            int body = Math.max(0, Math.min(1, (int) Reflect.call(sheet, "getBodyType")));
            int kind = ("female".equalsIgnoreCase((String) Reflect.call(sheet, "getGender")) ? 2 : 0) + body;
            for (int layer = 0; layer < LAYERS; layer++) {
                float[] color = (float[]) Reflect.call(sheet, COLORS[layer]);
                ONE.to = buffer.getBuffer(RenderType.entityTranslucent(SKINS[kind][layer]));
                ONE.at = 0;
                arm.render(pose, ONE, light, OverlayTexture.NO_OVERLAY, color[0], color[1], color[2], 1);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("Arm of the Hakaishin not drawn", e);
        }
    }

    /**
     * Where a side of the arm is in the picture of the race: left, top, width and height, or null for the sleeve, which this race does
     * not have. u and v: corner of the side in a Minecraft skin, in pixels.
     */
    static int[] side(float u, float v) {
        int column = Math.round(u), row = Math.round(v);
        boolean right = row < 32, left = row >= 48 && column < 48;
        if (!right && !left) return null;
        int across = column - (right ? 40 : 32);
        if (row == 16 || row == 48) return new int[]{0, 0, 8, 8};
        // Outer side, front, inner side, back: three pixels wide for thin arms.
        return new int[]{across == 0 || across == 7 || across == 8 ? 40 : 32, 16, 8, 24};
    }

    @Override
    public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v, int overlay, int light,
                       float nx, float ny, float nz) {
        float[] p = quad[at];
        p[0] = x;
        p[1] = y;
        p[2] = z;
        p[3] = red;
        p[4] = green;
        p[5] = blue;
        p[6] = alpha;
        p[U] = u * SKIN;
        p[V] = v * SKIN;
        p[9] = nx;
        p[10] = ny;
        p[11] = nz;
        this.overlay = overlay;
        this.light = light;
        if (++at < CORNERS) return;
        at = 0;
        send();
    }

    private void send() {
        float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = 0, bottom = 0;
        for (float[] p : quad) {
            left = Math.min(left, p[U]);
            top = Math.min(top, p[V]);
            right = Math.max(right, p[U]);
            bottom = Math.max(bottom, p[V]);
        }
        int[] side = side(left, top);
        if (side == null || right <= left || bottom <= top) return;
        for (float[] p : quad) {
            float u = (side[0] + side[2] * (p[U] - left) / (right - left)) / WIDE;
            float v = (side[1] + side[3] * (p[V] - top) / (bottom - top)) / TALL;
            to.vertex(p[0], p[1], p[2], p[3], p[4], p[5], p[6], u, v, overlay, light, p[9], p[10], p[11]);
        }
    }

    // A ModelPart only uses the method above.

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        return to.vertex(x, y, z);
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        return to.color(red, green, blue, alpha);
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        return to.uv(u, v);
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        return to.overlayCoords(u, v);
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        return to.uv2(u, v);
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        return to.normal(x, y, z);
    }

    @Override
    public void endVertex() {
        to.endVertex();
    }

    @Override
    public void defaultColor(int red, int green, int blue, int alpha) {
        to.defaultColor(red, green, blue, alpha);
    }

    @Override
    public void unsetDefaultColor() {
        to.unsetDefaultColor();
    }
}
