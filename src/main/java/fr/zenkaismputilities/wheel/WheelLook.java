package fr.zenkaismputilities.wheel;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Sfx;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What the wheel borrows from the server's (X key): sound, blur and character. Read from the modpack, never copied. */
public final class WheelLook {
    private WheelLook() {}

    private static final ResourceLocation BLUR = new ResourceLocation("dragonminez", "shaders/post/utility_blur.json");
    private static boolean blurred, searched;
    private static Method model;

    static void sound() {
        if (Settings.get().wheel.wheelSound) Sfx.play(Sfx.Slot.WHEEL);
    }

    static void click() {
        if (Settings.get().wheel.wheelSound) Sfx.play(Sfx.Slot.PICK);
    }

    /** Another effect already in place (spectator, shader) is left alone. */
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

    /** The character facing the screen. DragonMineZ's own corrects the size of large races. */
    public static void player(GuiGraphics g, int y, int scale) {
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
