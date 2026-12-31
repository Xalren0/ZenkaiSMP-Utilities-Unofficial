package fr.zenkaismputilities.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import fr.zenkaismputilities.render.fast.CrowdTargets;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Glowing outline of transformations. DragonMineZ redraws the player into a mask, then surrounds it. Three things went into it wrongly:
 * the enchantment glint, which fills whole faces even where the item is empty (the large square around weapons); the animated effects of
 * items; and outfits, whose depth falls exactly on that of the frame, hence holes at random from rounding.
 */
public final class GlowMask {
    private GlowMask() {}

    /** An outline buffer that is not DragonMineZ's. */
    public interface Outline {}

    /** Share of emptiness beyond which an animated image is an effect, not the matter of the item. */
    private static final double EMPTY = 0.7;
    /** Visible points per image: server effects have fewer than 1,200, animated wings 14,000. */
    private static final int LARGE = 4000;
    private static final Map<TextureAtlasSprite, Boolean> EFFECTS = new WeakHashMap<>();
    private static TextureAtlasSprite last;
    private static boolean lastEffect;

    /** The glint has no place in the mask: the item itself is already there. */
    public static boolean shine(RenderType type) {
        return type == RenderType.glint() || type == RenderType.glintDirect() || type == RenderType.glintTranslucent()
                || type == RenderType.entityGlint()
                || type == RenderType.entityGlintDirect() || type == RenderType.armorGlint() || type == RenderType.armorEntityGlint();
    }

    /**
     * The mask goes in front of its own picture by a hair; too little to be seen through a wall. Facing the camera, the slope no longer
     * counts: only the second number acts.
     */
    public static void closer() {
        RenderSystem.polygonOffset(-2f, -256f);
        RenderSystem.enablePolygonOffset();
    }

    public static void normal() {
        RenderSystem.polygonOffset(0f, 0f);
        RenderSystem.disablePolygonOffset();
    }

    /** True when this drawing also fills the mask. */
    public static boolean masked(VertexConsumer consumer) {
        if (consumer instanceof CrowdTargets.Twin twin) return masked(twin.zenkaismp$first()) || masked(twin.zenkaismp$second());
        return consumer instanceof CrowdTargets.Mask || consumer instanceof Outline;
    }

    /** The same drawing without the mask, or null when nothing is left. */
    public static VertexConsumer bare(VertexConsumer consumer) {
        if (consumer instanceof CrowdTargets.Mask || consumer instanceof Outline) return null;
        if (!(consumer instanceof CrowdTargets.Twin twin)) return consumer;
        VertexConsumer a = twin.zenkaismp$first(), b = twin.zenkaismp$second(), first = bare(a), second = bare(b);
        if (first == a && second == b) return consumer;
        return first == null ? second : second == null ? first : VertexMultiConsumer.create(first, second);
    }

    private static MultiBufferSource wearing;

    /** Only kept when it is an outline buffer: elsewhere, the armour keeps the one it chose. */
    public static void wearing(MultiBufferSource source) {
        wearing = source != null && OUTLINES.get(source.getClass()) ? source : null;
    }

    public static MultiBufferSource worn(MultiBufferSource usual) {
        return wearing == null ? usual : wearing;
    }

    private static final ClassValue<Boolean> OUTLINES = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            String name = type.getName();
            return name.equals("com.dragonminez.client.render.shader.TransformationMaskBufferSource")
                    || name.equals("com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel");
        }
    };

    public static boolean effect(BakedQuad quad) {
        TextureAtlasSprite sprite = quad.getSprite();
        if (sprite == null) return false;
        // Neighbouring faces almost always share the same image.
        if (sprite != last) {
            lastEffect = EFFECTS.computeIfAbsent(sprite, GlowMask::look);
            last = sprite;
        }
        return lastEffect;
    }

    /** null when no face is an effect. Otherwise, the faces of the effect (true) or of the item (false). */
    public static List<BakedQuad> split(VertexConsumer consumer, List<BakedQuad> quads, boolean effects) {
        if (quads.isEmpty() || !masked(consumer)) return null;
        for (int i = 0, n = quads.size(); i < n; i++)
            if (effect(quads.get(i))) return quads.stream().filter(quad -> effect(quad) == effects).toList();
        return null;
    }

    private static boolean look(TextureAtlasSprite sprite) {
        SpriteContents image = sprite.contents();
        String path = image.name().getPath(), name = path.substring(path.lastIndexOf('/') + 1);
        if (name.contains("fx")) return true;
        int[] frames = image.getUniqueFrames().limit(6).toArray();
        if (frames.length < 2) return false;
        long empty = 0, all = 0;
        for (int frame : frames) for (int y = 0; y < image.height(); y++) for (int x = 0; x < image.width();
                x++, all++) if (image.isTransparent(frame, x, y)) empty++;
        // A large animated image, like flapping wings, really is the item itself.
        return empty >= all * EMPTY && all - empty < (long) LARGE * frames.length;
    }
}
