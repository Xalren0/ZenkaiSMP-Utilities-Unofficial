package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Arme dans le dos : DragonMineZ y dessine toujours son modèle de base (Z Sword, Brave Sword, Power Pole), même si l'arme a un skin.
 * Le skin est dessiné à la place. Le serveur n'envoie que le nom de l'arme de base : pour les autres joueurs, on retient la dernière
 * arme vue dans leur main.
 */
public final class BackWeapon {
    private BackWeapon() {}

    private static final int REMEMBERED = 256;
    /** Le corps, en blocs : milieu du dos, et surface d'une armure. */
    private static final float MIDDLE = 1.05f, SURFACE = 0.2f, LONGEST = 2.2f;
    private static final Map<String, String> ANCHORS = Map.of("espada", "z_sword", "espadatrunks", "brave_sword", "baculo", "power_pole");
    private static final Map<String, Item> ITEMS = new java.util.HashMap<>();
    private static final Map<String, ItemStack> SEEN = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ItemStack> eldest) {
            return size() > REMEMBERED;
        }
    };
    private static final Map<BakedModel, Box> BOXES = new WeakHashMap<>();

    private record Box(float x, float y, float z, float wide, float tall, float deep) {}

    private static Player player;
    private static PoseStack.Pose body;

    /** Début du dessin des armes du dos, dans le repère du corps. */
    public static void start(Player who, PoseStack pose) {
        player = who;
        body = pose.last();
        if (who == Minecraft.getInstance().player) return;
        see(who, who.getMainHandItem());
        see(who, who.getOffhandItem());
    }

    public static void end() {
        player = null;
        body = null;
    }

    private static Item item(String name) {
        return ITEMS.computeIfAbsent(name, key -> ForgeRegistries.ITEMS.getValue(new ResourceLocation("dragonminez", key)));
    }

    private static String key(UUID id, String name) {
        return id + name;
    }

    private static void see(Player who, ItemStack held) {
        if (held.isEmpty()) return;
        for (String name : ANCHORS.values()) if (held.is(item(name))) SEEN.put(key(who.getUUID(), name), held);
    }

    /** Vrai si le modèle de base ne doit pas être dessiné : le skin l'est à sa place, ou il est déjà en main. */
    public static boolean replace(String anchor, PoseStack pose, MultiBufferSource buffers, int light) {
        String name = ANCHORS.get(anchor);
        if (name == null || player == null || body == null) return false;
        Item item = item(name);
        // Arme en main : ZenkaiExtra laisse le fourreau de l'arme de base, qui n'est pas celui du skin.
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        if (main.is(item)) return skin(main) != null;
        if (off.is(item)) return skin(off) != null;
        ItemStack stack = find(item, name);
        BakedModel model = stack == null ? null : skin(stack);
        if (model == null) return false;
        // Même épaule que l'arme de base.
        draw(stack, model, pose, buffers, light, name.equals("brave_sword") ? 135f : -135f);
        return true;
    }

    private static ItemStack find(Item item, String name) {
        if (player != Minecraft.getInstance().player) return SEEN.get(key(player.getUUID(), name));
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item) && skin(stack) != null) return stack;
        }
        return null;
    }

    /** Le modèle du skin, ou null si l'arme garde le sien. */
    private static BakedModel skin(ItemStack stack) {
        if (!stack.hasTag() || stack.getTag().getInt("CustomModelData") == 0) return null;
        var items = Minecraft.getInstance().getItemRenderer();
        BakedModel model = items.getModel(stack, player.level(), player, 0);
        return model == items.getModel(new ItemStack(stack.getItem()), player.level(), player, 0) || model.isCustomRenderer() ? null : model;
    }

    /** Taille de la main, posée à plat en travers du dos, la poignée à une épaule et la lame vers la hanche. */
    private static void draw(ItemStack stack, BakedModel model, PoseStack pose, MultiBufferSource buffers, int light, float angle) {
        Box box = BOXES.computeIfAbsent(model, BackWeapon::measure);
        // Le côté le plus mince contre le dos.
        boolean turned = box.wide <= box.deep;
        float thick = turned ? box.wide : box.deep, scale = Math.min(1f, LONGEST / Math.max(box.tall, 0.01f));
        pose.pushPose();
        pose.last().pose().set(body.pose());
        pose.last().normal().set(body.normal());
        pose.translate(0f, MIDDLE, SURFACE + thick * scale / 2f);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        if (turned) pose.mulPose(Axis.YP.rotationDegrees(90f));
        pose.scale(scale, scale, scale);
        pose.translate(-box.x, -box.y, -box.z);
        Minecraft.getInstance().getItemRenderer().render(stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }

    /** Place de l'arme une fois en main, sans ses effets : les éclairs du kanabo sont bien plus longs que lui. */
    private static Box measure(BakedModel model) {
        PoseStack pose = new PoseStack();
        BakedModel shown = model.applyTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, pose, false);
        pose.translate(-0.5f, -0.5f, -0.5f);
        Matrix4f at = pose.last().pose();
        Vector3f low = new Vector3f(Float.MAX_VALUE), high = new Vector3f(-Float.MAX_VALUE), point = new Vector3f();
        RandomSource random = RandomSource.create(42L);
        for (int side = 0; side < 7; side++) {
            List<BakedQuad> quads = shown.getQuads(null, side == 6 ? null : Direction.values()[side], random);
            for (BakedQuad quad : quads) {
                if (GlowMask.effect(quad)) continue;
                int[] data = quad.getVertices();
                int step = data.length / 4;
                for (int i = 0; i < 4; i++) {
                    at.transformPosition(Float.intBitsToFloat(data[i * step]), Float.intBitsToFloat(data[i * step + 1]), Float.intBitsToFloat(data[i * step + 2]), point);
                    low.min(point);
                    high.max(point);
                }
            }
        }
        if (low.x > high.x) return new Box(0f, 0f, 0f, 0.1f, 1f, 0.2f);
        return new Box((low.x + high.x) / 2f, (low.y + high.y) / 2f, (low.z + high.z) / 2f, high.x - low.x, high.y - low.y, high.z - low.z);
    }
}
