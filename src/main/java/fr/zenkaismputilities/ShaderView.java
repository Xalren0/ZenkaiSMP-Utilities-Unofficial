package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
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
 * Vue exacte de l'image en cours. Avec un shader, DragonMineZ et ZenkaiExtra dessinent les auras à la fin de l'image et
 * refont la vue avec deux angles seulement : en vol rapide, l'écran penche mais pas l'aura, qui se détache du personnage.
 */
@Mod.EventBusSubscriber(modid = ZenkaiSMPUtilities.ID, value = Dist.CLIENT)
public final class ShaderView {
    private ShaderView() {}

    private static final Matrix4f POSE = new Matrix4f();
    private static final Matrix3f NORMAL = new Matrix3f();
    private static boolean ready;

    /** Relevée après les particules : à la fin de l'image, la pile de l'événement contient la projection, pas la vue. */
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

    /** Un shader est-il actif ? Sans Oculus, non. */
    static boolean pack() {
        try {
            return PACK != null && (boolean) PACK.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    /** Le shader est-il en train de dessiner ses ombres ? */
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
            return MethodHandles.publicLookup().findVirtual(api, question, MethodType.methodType(boolean.class)).bindTo(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    /**
     * Un shader comme Photon change le mélange des couleurs image par image sans que le jeu le sache : le jeu le croit normal et ne
     * le remet pas. L'aura, dessinée après, s'ajoutait alors en entier et clignotait en blanc. Deux réglages différents forcent la remise.
     */
    private static void cleanBlend() {
        GlStateManager._enableBlend();
        GlStateManager._disableBlend();
        GlStateManager._blendFuncSeparate(GL11.GL_ZERO, GL11.GL_ZERO, GL11.GL_ZERO, GL11.GL_ZERO);
        RenderSystem.defaultBlendFunc();
    }

    /** Ce qui est dessiné ensuite reste caché derrière les blocs. */
    public static void solidBlocks() {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }

    /** Remplace la vue de cette pile. Faux si l'image n'en est pas là : le calcul d'origine reste. */
    public static boolean apply(PoseStack stack) {
        if (!ready) return false;
        stack.last().pose().set(POSE);
        stack.last().normal().set(NORMAL);
        return true;
    }
}
