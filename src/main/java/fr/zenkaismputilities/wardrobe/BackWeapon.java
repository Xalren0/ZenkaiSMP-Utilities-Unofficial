package fr.zenkaismputilities.wardrobe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.body.WeaponPlace;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.render.GlowMask;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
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

/**
 * Weapon on the back: DragonMineZ always draws its base model there (Z Sword, Brave Sword, Power Pole, katana), even when the weapon has
 * a skin, and nothing at all for the other weapons that can wear one. The skin is drawn instead, at the place chosen by its owner
 * (WeaponPlace). The server only sends the name of the
 * base weapon: for other players, the last weapon seen in their hand is remembered.
 */
public final class BackWeapon {
    private BackWeapon() {}

    private static final int REMEMBERED = 256;
    /** In blocks: a longer weapon is drawn smaller once put away. */
    private static final float LONGEST = 2f, DEPTH = 0.2f;
    /** Not seen again for longer than this, another player's weapon may have been sold or stored. */
    private static final long KEPT = 600_000;
    private static final Map<String, String> ANCHORS = Map.of("espada", "z_sword", "espadatrunks", "brave_sword", "baculo", "power_pole",
            "katana", "yajirobe_katana");
    private static final Map<String, Item> ITEMS = new HashMap<>();
    private static final Map<String, ItemStack> SEEN = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ItemStack> eldest) {
            return size() > REMEMBERED;
        }
    };
    /** Last weapon with a skin held by each player, whatever the base weapon. */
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
    /** There is already a weapon on this back. */
    private static boolean taken;
    /** Place chosen by this player, 0 for the usual one. */
    private static int place;
    /** The page where the place is chosen is open: a weapon is shown there whatever is in hand. */
    public static boolean tried;

    /** Start of the drawing of back weapons, in the body space. */
    public static void start(Player who, PoseStack pose) {
        who = MenuTwin.real(who);
        player = who;
        body = pose.last();
        taken = false;
        place = Bodies.weapon(who);
        last(who, who.getMainHandItem());
        if (who == Minecraft.getInstance().player) return;
        see(who, who.getMainHandItem());
        see(who, who.getOffhandItem());
    }

    /** End of the DragonMineZ weapons: the other weapons with a skin, which it knows nothing about. */
    public static void end(MultiBufferSource buffers, int light) {
        if (player != null && body != null && place != WeaponPlace.HIDDEN) {
            if (trying()) sample(buffers, light);
            else if (!taken) other(buffers, light);
        }
        player = null;
        body = null;
    }

    private static boolean trying() {
        return tried && player == Minecraft.getInstance().player;
    }

    /** The weapon in hand, one of the inventory, or a sword that everybody knows. */
    private static void sample(MultiBufferSource buffers, int light) {
        ItemStack stack = weapon(player.getMainHandItem()) ? player.getMainHandItem() : null;
        for (int i = 0; stack == null && i < player.getInventory().getContainerSize(); i++) {
            if (weapon(player.getInventory().getItem(i))) stack = player.getInventory().getItem(i);
        }
        if (stack == null) stack = new ItemStack(item("z_sword"));
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, 0);
        if (!model.isCustomRenderer()) draw(stack, model, new PoseStack(), buffers, light, WeaponPlace.or(place, WeaponPlace.LEFT_SHOULDER));
    }

    private static boolean weapon(ItemStack stack) {
        return stack.getItem() instanceof SwordItem && (skin(stack) != null || ANCHORS.containsValue(ForgeRegistries.ITEMS.getKey(stack.getItem()).getPath()));
    }

    private static void last(Player who, ItemStack held) {
        // A tool also has skins: only weapons go on the back.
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
        // A giant ape body has no weapon of its size.
        if (oozaru(player)) return;
        BakedModel model = skin(stack);
        if (model != null) draw(stack, model, new PoseStack(), buffers, light, WeaponPlace.or(place, WeaponPlace.LEFT_SHOULDER));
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

    /** True when the base model must not be drawn: the skin is drawn in its place, or it is already in hand. */
    public static boolean replace(Player who, String anchor, PoseStack pose, MultiBufferSource buffers, int light) {
        String name = ANCHORS.get(anchor);
        if (name == null) return false;
        // In first person, only the belt weapon is asked for, and alone.
        if (player == null || body == null) return Bodies.weapon(who) != 0;
        if (place == WeaponPlace.HIDDEN || trying()) return true;
        Item item = item(name);
        // Weapon in hand: ZenkaiExtra leaves the scabbard of the base weapon, which is not the one of the skin.
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        if (main.is(item)) return place != 0 || skin(main) != null;
        if (off.is(item)) return place != 0 || skin(off) != null;
        ItemStack stack = find(item, name);
        BakedModel model = stack == null ? null : skin(stack);
        if (model == null && place != 0) {
            stack = new ItemStack(item);
            model = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, 0);
            if (model.isCustomRenderer()) return false;
        }
        if (model == null) return false;
        if (place != 0) {
            draw(stack, model, pose, buffers, light, taken ? WeaponPlace.other(place) : place);
            return taken = true;
        }
        // The base katana stays at the belt when there is already a weapon on the back.
        if (taken) return !name.equals("yajirobe_katana");
        taken = true;
        // Same shoulder as the base weapon.
        draw(stack, model, pose, buffers, light, name.equals("brave_sword") ? WeaponPlace.RIGHT_SHOULDER : WeaponPlace.LEFT_SHOULDER);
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

    /** The model of the skin, or null when the weapon keeps its own. */
    private static BakedModel skin(ItemStack stack) {
        if (!stack.hasTag() || stack.getTag().getInt("CustomModelData") == 0) return null;
        var items = Minecraft.getInstance().getItemRenderer();
        BakedModel model = items.getModel(stack, player.level(), player, 0);
        return model == items.getModel(new ItemStack(stack.getItem()), player.level(), player, 0) || model.isCustomRenderer()
                ? null : model;
    }

    /** Hand size, laid flat against the body. */
    private static void draw(ItemStack stack, BakedModel model, PoseStack pose, MultiBufferSource buffers, int light, int where) {
        WeaponFit fit = FITS.computeIfAbsent(model, made -> measure(stack, made));
        float scale = (float) Math.min(1, LONGEST / Math.max(fit.length, 0.01)), length = (float) fit.length * scale;
        WeaponPlace.Spot spot = WeaponPlace.spot(where, fit.headUp, length);
        Vector3f along = spot.along(), across = spot.across(), out = new Vector3f(along).cross(across);
        Matrix3f from = new Matrix3f((float) fit.along[0], (float) fit.along[1], (float) fit.along[2], (float) fit.across[0],
                (float) fit.across[1],
                (float) fit.across[2], (float) fit.out[0], (float) fit.out[1], (float) fit.out[2]);
        Quaternionf turn = new Matrix3f(along, across, out).mul(from.transpose()).getNormalizedRotation(new Quaternionf());
        pose.pushPose();
        pose.last().pose().set(body.pose());
        pose.last().normal().set(body.normal());
        // Flipped, its other face is the one touching the body.
        boolean flipped = out.dot(spot.away()) < 0;
        float off = flipped ? (float) fit.thick * scale : 0;
        // A guard may sink into the body, never come out on the other side.
        off += Math.max(0, (float) (flipped ? fit.outer : fit.inner) * scale - DEPTH);
        pose.translate(spot.at().x + spot.away().x * off, spot.at().y + spot.away().y * off, spot.at().z + spot.away().z * off);
        pose.mulPose(turn);
        pose.scale(scale, scale, scale);
        pose.translate(-fit.rest[0], -fit.rest[1], -fit.rest[2]);
        Minecraft.getInstance().getItemRenderer()
                .render(stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }

    /** Place of the weapon once in hand, without its effects: the lightning of the kanabo is much longer than the kanabo itself. */
    private static WeaponFit measure(ItemStack stack, BakedModel model) {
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
                    at.transformPosition(Float.intBitsToFloat(data[i * step]), Float.intBitsToFloat(data[i * step + 1]),
                            Float.intBitsToFloat(data[i * step + 2]), corners[i]);
                }
                face(corners, found);
            }
        }
        // The weapons of DragonMineZ have no faces here: they are drawn by code, so this code is listened to.
        if (found.isEmpty()) Minecraft.getInstance().getItemRenderer().render(new ItemStack(stack.getItem()), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                false, new PoseStack(), type -> new Listener(found), 0, OverlayTexture.NO_OVERLAY, model);
        if (found.isEmpty()) found.add(new double[]{0, 0.5, 0, 1});
        double[] points = new double[found.size() * 3], weights = new double[found.size()];
        for (int i = 0; i < weights.length; i++) {
            System.arraycopy(found.get(i), 0, points, i * 3, 3);
            weights[i] = found.get(i)[3];
        }
        return new WeaponFit(points, weights);
    }

    private static void face(Vector3f[] corners, List<double[]> found) {
        double area = new Vector3f(corners[2]).sub(corners[0]).cross(new Vector3f(corners[3]).sub(corners[1])).length() / 2;
        if (area > 0) for (Vector3f corner : corners) found.add(new double[]{corner.x, corner.y, corner.z, area});
    }

    /** Keeps the faces instead of drawing them. */
    private static final class Listener implements VertexConsumer {
        private final List<double[]> found;
        private final Vector3f[] corners = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        private int count;

        private Listener(List<double[]> found) {
            this.found = found;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            corners[count].set(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            if (++count < 4) return;
            count = 0;
            face(corners, found);
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {}

        @Override
        public void unsetDefaultColor() {}
    }
}
