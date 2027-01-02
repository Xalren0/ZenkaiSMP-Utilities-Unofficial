package fr.zenkaismputilities.camera;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Effects of photo mode: petals, leaves, embers... around the character, on this screen only. */
public final class Ambience {
    private Ambience() {}

    /** How a speck moves. */
    enum Way { FALL, RISE, WANDER, SPARK }

    /**
     * @param images how many drawings it has, named after the effect
     * @param size   half width, in blocks
     * @param speed  blocks per tick, up or down
     * @param sway   how far it drifts aside
     * @param flat   a thin object that tumbles; otherwise it always faces the camera
     * @param glow   lit even at night
     * @param most   number of specks with the slider at the end
     */
    enum Effect {
        PETALS(() -> L.t("Cherry petals"), 3, 0.09f, 0.035f, 0.030f, true, false, Way.FALL, 160, 700),
        LEAVES(() -> L.t("Autumn leaves"), 3, 0.11f, 0.045f, 0.035f, true, false, Way.FALL, 140, 400),
        SNOWFLAKES(() -> L.t("Snowflakes"), 3, 0.05f, 0.025f, 0.015f, false, false, Way.FALL, 200, 900),
        FEATHERS(() -> L.t("White feathers"), 2, 0.14f, 0.022f, 0.040f, true, false, Way.FALL, 220, 220),
        EMBERS(() -> L.t("Embers"), 2, 0.035f, 0.045f, 0.025f, false, true, Way.RISE, 90, 700),
        KI(() -> L.t("Rising ki"), 2, 0.09f, 0.085f, 0.004f, false, true, Way.RISE, 60, 350),
        STONES(() -> L.t("Floating stones"), 3, 0.10f, 0.014f, 0.003f, false, false, Way.RISE, 160, 260),
        FIREFLIES(() -> L.t("Fireflies"), 1, 0.06f, 0.004f, 0.030f, false, true, Way.WANDER, 160, 260),
        GOLD(() -> L.t("Golden dust"), 2, 0.035f, 0.006f, 0.010f, false, true, Way.WANDER, 140, 900),
        SPARKS(() -> L.t("Ki sparks"), 3, 0.32f, 0, 0, false, true, Way.SPARK, 7, 60);

        final Supplier<String> title;
        final int images, life, most;
        final float size, speed, sway;
        final boolean flat, glow;
        final Way way;

        Effect(Supplier<String> title, int images, float size, float speed, float sway, boolean flat, boolean glow, Way way, int life,
               int most) {
            this.title = title;
            this.images = images;
            this.size = size;
            this.speed = speed;
            this.sway = sway;
            this.flat = flat;
            this.glow = glow;
            this.way = way;
            this.life = life;
            this.most = most;
        }

        String file(int image) {
            return name().toLowerCase(java.util.Locale.ROOT) + "_" + image;
        }
    }

    /** Blocks around the character: aside, under and above. */
    private static final double AROUND = 8, UNDER = 3, ABOVE = 7;
    /** Ki, stones and sparks belong to a fighter: closer. */
    private static final double CLOSE = 5;
    private static final int FADE = 12;

    private static final List<Speck> SPECKS = new ArrayList<>();
    private static Effect effect;
    private static double amount = 0.5;

    static Effect effect() {
        return effect;
    }

    static double amount() {
        return amount;
    }

    /** The air is full at once: with the time stopped, nothing would ever come. Null: none. */
    static void choose(Effect wanted) {
        effect = wanted;
        SPECKS.forEach(Speck::remove);
        SPECKS.clear();
        fill(true);
    }

    static void amount(double part) {
        amount = part;
        int wanted = wanted();
        while (SPECKS.size() > wanted) SPECKS.remove(SPECKS.size() - 1).remove();
        fill(true);
    }

    private static int wanted() {
        return effect == null ? 0 : (int) Math.round(effect.most * amount);
    }

    static void tick() {
        SPECKS.removeIf(speck -> !speck.isAlive());
        if (!PhotoScene.frozen()) fill(false);
    }

    private static void fill(boolean everyAge) {
        Minecraft mc = Minecraft.getInstance();
        if (effect == null || mc.level == null || mc.player == null) return;
        boolean close = effect.way == Way.SPARK || effect == Effect.KI || effect == Effect.STONES;
        RandomSource random = mc.level.random;
        Vec3 middle = mc.player.position();
        // Some of these places are inside a wall: twice as many tries as specks.
        for (int tries = (wanted() - SPECKS.size()) * 2; tries > 0 && SPECKS.size() < wanted(); tries--) {
            double side = close ? CLOSE : AROUND, angle = random.nextDouble() * Math.PI * 2, far = side * Math.sqrt(random.nextDouble());
            double x = middle.x + Math.cos(angle) * far, z = middle.z + Math.sin(angle) * far,
                    y = middle.y + (close ? random.nextDouble() * 4 - 0.5 : random.nextDouble() * (UNDER + ABOVE) - UNDER);
            if (mc.level.getBlockState(BlockPos.containing(x, y, z)).isSolidRender(mc.level, BlockPos.containing(x, y, z))) continue;
            Speck speck = new Speck(mc.level, x, y, z, effect, everyAge);
            SPECKS.add(speck);
            mc.particleEngine.add(speck);
        }
    }

    /** One petal, leaf, spark... */
    public static final class Speck extends TextureSheetParticle {
        private final Effect kind;
        private final Vector3f axis;
        private final float turn, phase;
        private float angle, angleO;
        private final Quaternionf facing = new Quaternionf();
        private final Vector3f corner = new Vector3f();

        private Speck(ClientLevel level, double x, double y, double z, Effect kind, boolean everyAge) {
            super(level, x, y, z);
            this.kind = kind;
            TextureAtlas atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
            setSprite(atlas.getSprite(new ResourceLocation(ZenkaiSMPUtilities.ID, kind.file(random.nextInt(kind.images)))));
            lifetime = Math.max(3, (int) (kind.life * (0.7 + random.nextDouble() * 0.6)));
            if (everyAge) age = (int) (lifetime * (0.15 + random.nextDouble() * 0.6));
            quadSize = kind.size * (0.65f + random.nextFloat() * 0.7f);
            hasPhysics = kind.way == Way.FALL;
            axis = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).normalize();
            // Ki rises straight up.
            turn = kind == Effect.KI ? 0 : (random.nextFloat() - 0.5f) * (kind.flat ? 0.22f : 0.08f);
            phase = random.nextFloat() * Mth.TWO_PI;
            angle = angleO = kind == Effect.KI ? 0 : phase;
            setSize(0.05f, 0.05f);
            alpha = shown();
        }

        /** It comes and goes little by little, and a firefly blinks. */
        private float shown() {
            if (kind.way == Way.SPARK) return 1;
            float part = Math.min(1, Math.min(age, lifetime - age) / (float) FADE);
            return kind == Effect.FIREFLIES ? part * (0.55f + 0.45f * Mth.sin(age * 0.18f + phase)) : part;
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            angleO = angle;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            alpha = Mth.clamp(shown(), 0, 1);
            if (kind.way == Way.SPARK || onGround) return;
            float wave = age * 0.06f + phase;
            xd = Mth.sin(wave) * kind.sway + (kind.way == Way.FALL ? 0.012 : 0);
            zd = Mth.cos(wave * 0.8f) * kind.sway;
            yd = switch (kind.way) {
                case FALL -> -kind.speed * (0.75f + 0.25f * Mth.sin(wave * 1.7f));
                case RISE -> kind.speed;
                default -> Mth.sin(wave * 0.6f) * kind.speed;
            };
            angle += turn;
            move(xd, yd, zd);
        }

        @Override
        public void render(VertexConsumer to, Camera camera, float partial) {
            Vec3 eye = camera.getPosition();
            float px = (float) (Mth.lerp(partial, xo, x) - eye.x), py = (float) (Mth.lerp(partial, yo, y) - eye.y),
                    pz = (float) (Mth.lerp(partial, zo, z) - eye.z), now = Mth.lerp(partial, angleO, angle);
            if (kind.flat) facing.rotationAxis(now, axis);
            else facing.set(camera.rotation()).rotateZ(now);
            int light = kind.glow ? LightTexture.FULL_BRIGHT : getLightColor(partial);
            side(to, px, py, pz, light, 1);
            // A thin object is seen from both sides.
            if (kind.flat) side(to, px, py, pz, light, -1);
        }

        private void side(VertexConsumer to, float px, float py, float pz, int light, int way) {
            corner(to, px, py, pz, -way, -1, way > 0 ? getU1() : getU0(), getV1(), light);
            corner(to, px, py, pz, -way, 1, way > 0 ? getU1() : getU0(), getV0(), light);
            corner(to, px, py, pz, way, 1, way > 0 ? getU0() : getU1(), getV0(), light);
            corner(to, px, py, pz, way, -1, way > 0 ? getU0() : getU1(), getV1(), light);
        }

        private void corner(VertexConsumer to, float px, float py, float pz, int cx, int cy, float u, float v, int light) {
            corner.set(cx * quadSize, cy * quadSize, 0).rotate(facing);
            to.vertex(px + corner.x, py + corner.y, pz + corner.z).uv(u, v).color(rCol, gCol, bCol, alpha).uv2(light).endVertex();
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }
}
