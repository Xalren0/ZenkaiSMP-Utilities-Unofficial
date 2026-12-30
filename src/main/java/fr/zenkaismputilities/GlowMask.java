package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Contour lumineux des transformations. DragonMineZ redessine le joueur dans un masque, puis l'entoure. Trois choses y entraient mal :
 * le reflet d'enchantement, qui remplit des faces entières même là où l'objet est vide (le grand carré autour des armes) ;
 * les effets animés des objets ; et les tenues, dont la profondeur tombe pile sur celle de l'image, donc trouées au hasard des arrondis.
 */
public final class GlowMask {
    private GlowMask() {}

    /** Un tampon de contour qui n'est pas celui de DragonMineZ. */
    public interface Outline {}

    /** Part de vide au-delà de laquelle une image animée est un effet, pas la matière de l'objet. */
    private static final double EMPTY = 0.7;
    /** Points visibles par image : les effets du serveur en ont moins de 1 200, les ailes animées 14 000. */
    private static final int LARGE = 4000;
    private static final Map<TextureAtlasSprite, Boolean> EFFECTS = new WeakHashMap<>();

    /** Le reflet n'a pas sa place dans le masque : l'objet lui-même y est déjà. */
    public static boolean shine(RenderType type) {
        return type == RenderType.glint() || type == RenderType.glintDirect() || type == RenderType.glintTranslucent() || type == RenderType.entityGlint()
                || type == RenderType.entityGlintDirect() || type == RenderType.armorGlint() || type == RenderType.armorEntityGlint();
    }

    /** Le masque passe devant sa propre image d'un cheveu ; trop peu pour se voir à travers un mur. Face à la caméra, la pente ne compte plus : seul le second nombre agit. */
    public static void closer() {
        RenderSystem.polygonOffset(-2f, -256f);
        RenderSystem.enablePolygonOffset();
    }

    public static void normal() {
        RenderSystem.polygonOffset(0f, 0f);
        RenderSystem.disablePolygonOffset();
    }

    /** Vrai si ce dessin remplit aussi le masque. */
    static boolean masked(VertexConsumer consumer) {
        if (consumer instanceof CrowdTargets.Twin twin) return masked(twin.zenkaismp$first()) || masked(twin.zenkaismp$second());
        return consumer instanceof CrowdTargets.Mask || consumer instanceof Outline;
    }

    /** Le même dessin sans le masque, ou null s'il ne reste rien. */
    public static VertexConsumer bare(VertexConsumer consumer) {
        if (consumer instanceof CrowdTargets.Mask || consumer instanceof Outline) return null;
        if (!(consumer instanceof CrowdTargets.Twin twin)) return consumer;
        VertexConsumer a = twin.zenkaismp$first(), b = twin.zenkaismp$second(), first = bare(a), second = bare(b);
        if (first == a && second == b) return consumer;
        return first == null ? second : second == null ? first : VertexMultiConsumer.create(first, second);
    }

    private static MultiBufferSource wearing;

    /** Gardé seulement si c'est un tampon de contour : ailleurs, l'armure garde celui qu'elle a choisi. */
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
            return name.equals("com.dragonminez.client.render.shader.TransformationMaskBufferSource") || name.equals("com.nonopichy.yggdrasilremake.client.zenkai.aura.angel.CapturaAngel");
        }
    };

    static boolean effect(BakedQuad quad) {
        TextureAtlasSprite sprite = quad.getSprite();
        return sprite != null && EFFECTS.computeIfAbsent(sprite, GlowMask::look);
    }

    /** null si aucune face n'est un effet. Sinon, les faces de l'effet (true) ou de l'objet (false). */
    public static List<BakedQuad> split(VertexConsumer consumer, List<BakedQuad> quads, boolean effects) {
        if (quads.isEmpty() || !masked(consumer)) return null;
        for (int i = 0, n = quads.size(); i < n; i++) if (effect(quads.get(i))) return quads.stream().filter(quad -> effect(quad) == effects).toList();
        return null;
    }

    private static boolean look(TextureAtlasSprite sprite) {
        SpriteContents image = sprite.contents();
        String path = image.name().getPath(), name = path.substring(path.lastIndexOf('/') + 1);
        if (name.contains("fx")) return true;
        int[] frames = image.getUniqueFrames().limit(6).toArray();
        if (frames.length < 2) return false;
        long empty = 0, all = 0;
        for (int frame : frames) for (int y = 0; y < image.height(); y++) for (int x = 0; x < image.width(); x++, all++) if (image.isTransparent(frame, x, y)) empty++;
        // Une grande image animée, comme des ailes qui battent, est bien l'objet lui-même.
        return empty >= all * EMPTY && all - empty < (long) LARGE * frames.length;
    }
}
