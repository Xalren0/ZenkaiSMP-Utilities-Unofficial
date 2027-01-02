package fr.zenkaismputilities.ui;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.WardrobeApi;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The player's character in the wardrobe, with the previewed outfit and its aura. */
public final class Mannequin {
    private Mannequin() {}

    private static final float[] KI = {0.4f, 0.7f, 1f};
    private static Method body, aura;
    private static boolean noBody, noAura;

    /** (x, y): the feet. turn: 0 facing, 180 from behind. tried: aura to draw, or null. */
    public static void draw(GuiGraphics g, int x, int y, int size, float turn, String tried, float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        int scale = Math.max(1, Math.round(size * shrink(player)));
        float bodyRot = player.yBodyRot, bodyO = player.yBodyRotO, yaw = player.getYRot(), pitch = player.getXRot(),
                head = player.yHeadRot, headO = player.yHeadRotO;
        Preview.begin();
        g.pose().pushPose();
        try {
            String style = tried == null ? "" : tried.startsWith(PresetLogic.FREE_3D)
                    ? tried.substring(PresetLogic.FREE_3D.length()) : WardrobeApi.cosmetic3D(tried);
            if (tried != null && style.isEmpty()) flames(g, player, tried, x, y, size);
            player.yBodyRot = player.yBodyRotO = 180 + turn;
            player.setYRot(180 + turn);
            player.setXRot(0);
            player.yHeadRot = player.yHeadRotO = 180 + turn;
            g.pose().translate(0, 0, 100);
            body(g, x, y, scale, player);
            if (!style.isEmpty()) aura(g, x, y, scale, player, partialTick);
        } finally {
            g.pose().popPose();
            Preview.end();
            Preview.giveBack();
            player.yBodyRot = bodyRot;
            player.yBodyRotO = bodyO;
            player.setYRot(yaw);
            player.setXRot(pitch);
            player.yHeadRot = head;
            player.yHeadRotO = headO;
        }
    }

    /** Large races and transformations keep the same size on screen, as in the DragonMineZ menus. */
    private static float shrink(Player player) {
        try {
            Object stats = Reflect.stats(player);
            if (stats == null) return 1;
            Float[] model = (Float[]) Reflect.call(Reflect.call(stats, "getCharacter"), "getResolvedModelScaling");
            float now = (model[0] + model[1]) / 2;
            return now > 1 ? 0.9375f / now : 1;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return 1;
        }
    }

    private static void body(GuiGraphics g, int x, int y, int scale, LocalPlayer player) {
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
        if (!noBody) {
            try {
                if (body == null) body = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.gui.DungeonKit").getMethod("renderEntitySafe",
                        GuiGraphics.class, int.class, int.class, int.class, Quaternionf.class, LivingEntity.class);
                body.invoke(null, g, x, y, scale, pose, player);
                return;
            } catch (ReflectiveOperationException | LinkageError e) {
                noBody = true;
                ZenkaiSMPUtilities.LOGGER.info("Character drawing of ZenkaiExtra not found, using the game's");
            }
        }
        InventoryScreen.renderEntityInInventory(g, x, y, scale, new Vector3f(), pose, null, player);
    }

    private static void aura(GuiGraphics g, int x, int y, int scale, LocalPlayer player, float partialTick) {
        if (noAura) return;
        try {
            if (aura == null) aura = Class.forName("com.dragonminez.client.render.effects.AuraRenderer").getMethod("renderGuiAura",
                    Player.class, PoseStack.class, Matrix4f.class, int.class, int.class, int.class, float.class);
            var window = Minecraft.getInstance().getWindow();
            Matrix4f view = new Matrix4f().ortho(0, window.getGuiScaledWidth(), window.getGuiScaledHeight(), 0, -10000, 10000);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            aura.invoke(null, player, g.pose(), view, x, y, scale, partialTick);
        } catch (ReflectiveOperationException | LinkageError e) {
            noAura = true;
            ZenkaiSMPUtilities.LOGGER.warn("3D aura of DragonMineZ not drawable", e);
        }
    }

    /** Flat aura: four 256 pixel images, blended into one another as in the server menus. */
    private static void flames(GuiGraphics g, Player player, String id, int x, int y, int size) {
        ResourceLocation image = WardrobeApi.flames(id);
        float tall = size * 1.85f;
        int side = Math.round(tall * 2.05f), left = x - side / 2, top = Math.round(y - tall * 0.84f - side / 2f);
        double time = System.currentTimeMillis() % 1_000_000 / 100.0;
        int frame = (int) time % 4;
        float part = (float) (time - Math.floor(time));
        float[] ki = ki(player);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        try {
            for (int pass = 0; pass < 2; pass++) {
                g.setColor(ki[0], ki[1], ki[2], 0.85f * (pass == 0 ? 1 - part : part));
                g.blit(image, left, top, side, side, (frame + pass) % 4 * 256f, 0f, 256, 256, 1024, 256);
            }
        } finally {
            g.setColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
        }
    }

    private static float[] ki(Player player) {
        try {
            Object stats = Reflect.stats(player);
            float[] color = stats == null ? null : (float[]) Reflect.call(Reflect.call(stats, "getCharacter"), "getRgbAuraColor");
            return color == null || color.length < 3 ? KI : color;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return KI;
        }
    }
}
