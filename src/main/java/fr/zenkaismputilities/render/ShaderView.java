package fr.zenkaismputilities.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * Exact view of the current frame. With a shader, DragonMineZ and ZenkaiExtra draw the auras at the end of the frame and rebuild the view
 * with two angles only: in fast flight, the screen tilts but not the aura, which comes away from the character.
 */
@Mod.EventBusSubscriber(modid = ZenkaiSMPUtilities.ID, value = Dist.CLIENT)
public final class ShaderView {
    private ShaderView() {}

    private static final Matrix4f POSE = new Matrix4f();
    private static final Matrix3f NORMAL = new Matrix3f();
    private static boolean ready;

    /** Recorded after the particles: at the end of the frame, the stack of the event holds the projection, not the view. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && pack()) cleanBlend();
        GalaxyView.stage(event);
        CapeLight.stage(event);
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        POSE.set(event.getPoseStack().last().pose());
        NORMAL.set(event.getPoseStack().last().normal());
        ready = true;
    }

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        ready = false;
    }

    /** Is a shader active? Without Oculus, no. */
    public static boolean pack() {
        try {
            return PACK != null && (boolean) PACK.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    /** Is the shader drawing its shadows? */
    public static boolean shadows() {
        try {
            return SHADOWS != null && (boolean) SHADOWS.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    private static final MethodHandle PACK = find("isShaderPackInUse");
    private static final MethodHandle SHADOWS = find("isRenderingShadowPass");

    private static MethodHandle find(String question) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return MethodHandles.publicLookup().findVirtual(api, question, MethodType.methodType(boolean.class))
                    .bindTo(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    /**
     * A shader like Photon changes the colour blending image by image without the game knowing: the game believes it is normal and does
     * not restore it. The aura, drawn afterwards, was then added in full and flashed white. Two different settings force it to be
     * restored.
     */
    private static void cleanBlend() {
        GlStateManager._enableBlend();
        GlStateManager._disableBlend();
        GlStateManager._blendFuncSeparate(GL11.GL_ZERO, GL11.GL_ZERO, GL11.GL_ZERO, GL11.GL_ZERO);
        RenderSystem.defaultBlendFunc();
    }

    /** Whatever is drawn next stays hidden behind blocks. */
    public static void solidBlocks() {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }

    /** Replaces the view of this stack. False when the frame is not there yet: the original computation stays. */
    public static boolean apply(PoseStack stack) {
        if (!ready) return false;
        stack.last().pose().set(POSE);
        stack.last().normal().set(NORMAL);
        return true;
    }
}
