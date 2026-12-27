package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Method;

/** Ce que la roue emprunte à celle du serveur (touche X) : son, flou et personnage. Lu dans le modpack, jamais copié. */
final class WheelLook {
    private WheelLook() {}

    private static final ResourceLocation BLUR = new ResourceLocation("dragonminez", "shaders/post/utility_blur.json");
    private static boolean blurred, searched;
    private static Method model;

    static void sound() {
        if (Settings.get().wheelSound) Sfx.play(Sfx.Slot.WHEEL);
    }

    static void click() {
        if (Settings.get().wheelSound) Sfx.play(Sfx.Slot.PICK);
    }

    /** Un autre effet déjà en place (spectateur, shader) est laissé tranquille. */
    static void blur() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer.currentEffect() != null || mc.getResourceManager().getResource(BLUR).isEmpty()) return;
        try {
            mc.gameRenderer.loadEffect(BLUR);
            blurred = ours(mc.gameRenderer.currentEffect());
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Wheel blur unavailable", e);
        }
    }

    static void sharp() {
        Minecraft mc = Minecraft.getInstance();
        if (blurred && ours(mc.gameRenderer.currentEffect())) mc.gameRenderer.shutdownEffect();
        blurred = false;
    }

    private static boolean ours(PostChain effect) {
        return effect != null && BLUR.toString().equals(effect.getName());
    }

    /** Le personnage de face. Celui de DragonMineZ corrige la taille des grandes races. */
    static void player(GuiGraphics g, int y, int scale) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        if (!searched) {
            searched = true;
            try {
                Class<?> type = Class.forName("com.dragonminez.client.gui.radial.ModelFormPreview");
                model = type.getMethod("render", GuiGraphics.class, int.class, int.class, int.class, float.class, float.class,
                        Class.forName("com.dragonminez.client.gui.radial.FormPreview"));
            } catch (ReflectiveOperationException | LinkageError e) {
                ZenkaiSMPUtilities.LOGGER.info("DragonMineZ wheel model not found, using the game's");
            }
        }
        if (model != null) {
            try {
                model.invoke(null, g, 0, y, scale, 0f, (float) y, null);
                return;
            } catch (ReflectiveOperationException e) {
                model = null;
                ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ wheel model failed, using the game's", e);
            }
        }
        float body = player.yBodyRot, yaw = player.getYRot(), pitch = player.getXRot(), head = player.yHeadRot, headO = player.yHeadRotO;
        player.yBodyRot = 180;
        player.setYRot(180);
        player.setXRot(0);
        player.yHeadRot = player.yHeadRotO = 180;
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);
        try {
            InventoryScreen.renderEntityInInventory(g, 0, y, scale, new Vector3f(), new Quaternionf().rotateZ((float) Math.PI),
                    new Quaternionf(), player);
        } finally {
            g.pose().popPose();
            player.yBodyRot = body;
            player.setYRot(yaw);
            player.setXRot(pitch);
            player.yHeadRot = head;
            player.yHeadRotO = headO;
        }
    }
}
