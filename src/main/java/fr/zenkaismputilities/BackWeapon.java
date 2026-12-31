package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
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
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Arme dans le dos : DragonMineZ y dessine toujours son modèle de base (Z Sword, Brave Sword, Power Pole, katana), même si l'arme a un
 * skin, et rien du tout pour les autres armes qui peuvent en porter un. Le skin est dessiné à la place. Le serveur n'envoie que le nom de
 * l'arme de base : pour les autres joueurs, on retient la dernière arme vue dans leur main.
 */
public final class BackWeapon {
    private BackWeapon() {}

    private static final int REMEMBERED = 256;
    /** Le corps, en blocs : milieu du dos, et surface d'une armure. */
    private static final float MIDDLE = 1.05f, SURFACE = 0.2f, LONGEST = 2f;
    /** Plus longtemps sans la revoir, l'arme d'un autre joueur est peut-être vendue ou rangée. */
    private static final long KEPT = 600_000;
    private static final Map<String, String> ANCHORS = Map.of("espada", "z_sword", "espadatrunks", "brave_sword", "baculo", "power_pole", "katana", "yajirobe_katana");
    private static final Map<String, Item> ITEMS = new java.util.HashMap<>();
    private static final Map<String, ItemStack> SEEN = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ItemStack> eldest) {
            return size() > REMEMBERED;
        }
    };
    /** Dernière arme à skin tenue par chacun, quelle que soit l'arme de base. */
    private static final Map<UUID, Last> LAST = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Last> eldest) {
            return size() > REMEMBERED;
        }
    };
    private static final Map<BakedModel, WeaponFit> FITS = new WeakHashMap<>();

    private record Last(ItemStack stack, long at) {}


    private static Player player;
    private static PoseStack.Pose body;
    /** Une arme est déjà sur ce dos. */
    private static boolean taken;

    /** Début du dessin des armes du dos, dans le repère du corps. */
    public static void start(Player who, PoseStack pose) {
        who = MenuTwin.real(who);
        player = who;
        body = pose.last();
        taken = false;
        last(who, who.getMainHandItem());
        if (who == Minecraft.getInstance().player) return;
        see(who, who.getMainHandItem());
        see(who, who.getOffhandItem());
    }

    /** Fin des armes de DragonMineZ : les autres armes à skin, dont il ne sait rien. */
    public static void end(MultiBufferSource buffers, int light) {
        if (player != null && body != null && !taken) other(buffers, light);
        player = null;
        body = null;
    }

    private static void last(Player who, ItemStack held) {
        // Un outil a aussi des skins : seules les armes vont dans le dos.
        if (Preview.holds(held)) return;
        if (!(held.getItem() instanceof SwordItem) || !held.hasTag() || held.getTag().getInt("CustomModelData") == 0) return;
        Last known = LAST.get(who.getUUID());
        long now = Util.getMillis();
        if (known == null || known.stack != held || now - known.at > 1000) LAST.put(who.getUUID(), new Last(held, now));
    }

    private static void other(MultiBufferSource buffers, int light) {
        Last last = LAST.get(player.getUUID());
        if (last == null) return;
        ItemStack stack = last.stack;
        if (ANCHORS.containsValue(ForgeRegistries.ITEMS.getKey(stack.getItem()).getPath())) return;
        if (player.getMainHandItem().is(stack.getItem()) || player.getOffhandItem().is(stack.getItem())) return;
        if (player == Minecraft.getInstance().player ? !player.getInventory().contains(stack) : Util.getMillis() - last.at > KEPT) return;
        // Un corps de singe géant n'a pas d'arme de sa taille.
        if (oozaru(player)) return;
        BakedModel model = skin(stack);
        if (model != null) draw(stack, model, new PoseStack(), buffers, light, -1);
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
        // Le katana de base reste à la ceinture si une arme est déjà dans le dos.
        if (taken) return !name.equals("yajirobe_katana");
        taken = true;
        // Même épaule que l'arme de base.
        draw(stack, model, pose, buffers, light, name.equals("brave_sword") ? 1 : -1);
        return true;
    }

    private static boolean oozaru(Player who) {
        try {
            Object stats = Reflect.stats(who), character = stats == null ? null : Reflect.call(stats, "getCharacter");
            return character == null || (boolean) Reflect.call(character, "isOozaruCached");
        } catch (ReflectiveOperationException e) {
            return true;
        }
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

    /** Taille de la main, posée à plat en travers du dos : le manche à une épaule et la lame vers la hanche, ou la tête en haut pour une hache. */
    private static void draw(ItemStack stack, BakedModel model, PoseStack pose, MultiBufferSource buffers, int light, int shoulder) {
        WeaponFit fit = FITS.computeIfAbsent(model, BackWeapon::measure);
        float scale = (float) Math.min(1, LONGEST / Math.max(fit.length, 0.01)), half = (float) Math.sqrt(0.5), sign = fit.headUp ? 1 : -1;
        // Direction du bout de l'arme, puis de son côté chargé : vers le haut ou vers l'extérieur, jamais dans les jambes.
        Vector3f along = new Vector3f(shoulder * half * sign, half * sign, 0f), across = new Vector3f(-along.y, along.x, 0f);
        if (across.y < 0) across.negate();
        Vector3f out = new Vector3f(along).cross(across);
        Matrix3f from = new Matrix3f((float) fit.along[0], (float) fit.along[1], (float) fit.along[2], (float) fit.across[0], (float) fit.across[1],
                (float) fit.across[2], (float) fit.out[0], (float) fit.out[1], (float) fit.out[2]);
        Quaternionf turn = new Matrix3f(along, across, out).mul(from.transpose()).getNormalizedRotation(new Quaternionf());
        pose.pushPose();
        pose.last().pose().set(body.pose());
        pose.last().normal().set(body.normal());
        pose.translate(0f, MIDDLE, SURFACE);
        // Retournée, c'est son autre face qui touche le dos.
        if (out.z < 0) pose.translate(0f, 0f, (float) fit.thick * scale);
        pose.mulPose(turn);
        pose.scale(scale, scale, scale);
        pose.translate(-fit.rest[0], -fit.rest[1], -fit.rest[2]);
        Minecraft.getInstance().getItemRenderer().render(stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }

    /** Place de l'arme une fois en main, sans ses effets : les éclairs du kanabo sont bien plus longs que lui. */
    private static WeaponFit measure(BakedModel model) {
        PoseStack pose = new PoseStack();
        BakedModel shown = model.applyTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, pose, false);
        pose.translate(-0.5f, -0.5f, -0.5f);
        Matrix4f at = pose.last().pose();
        List<double[]> found = new ArrayList<>();
        Vector3f[] corners = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        RandomSource random = RandomSource.create(42L);
        for (int side = 0; side < 7; side++) {
            List<BakedQuad> quads = shown.getQuads(null, side == 6 ? null : Direction.values()[side], random);
            for (BakedQuad quad : quads) {
                if (GlowMask.effect(quad)) continue;
                int[] data = quad.getVertices();
                int step = data.length / 4;
                for (int i = 0; i < 4; i++) {
                    at.transformPosition(Float.intBitsToFloat(data[i * step]), Float.intBitsToFloat(data[i * step + 1]), Float.intBitsToFloat(data[i * step + 2]), corners[i]);
                }
                double area = new Vector3f(corners[2]).sub(corners[0]).cross(new Vector3f(corners[3]).sub(corners[1])).length() / 2;
                if (area > 0) for (Vector3f corner : corners) found.add(new double[]{corner.x, corner.y, corner.z, area});
            }
        }
        if (found.isEmpty()) found.add(new double[]{0, 0.5, 0, 1});
        double[] points = new double[found.size() * 3], weights = new double[found.size()];
        for (int i = 0; i < weights.length; i++) {
            System.arraycopy(found.get(i), 0, points, i * 3, 3);
            weights[i] = found.get(i)[3];
        }
        return new WeaponFit(points, weights);
    }
}
