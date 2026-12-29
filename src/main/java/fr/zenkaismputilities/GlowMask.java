package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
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

    /** Part de vide au-delà de laquelle une image animée est un effet, pas la matière de l'objet. */
    private static final double EMPTY = 0.7;
    private static final Map<TextureAtlasSprite, Boolean> EFFECTS = new WeakHashMap<>();

    /** Le reflet n'a pas sa place dans le masque : l'objet lui-même y est déjà. */
    public static boolean shine(RenderType type) {
        return type == RenderType.glint() || type == RenderType.glintDirect() || type == RenderType.glintTranslucent() || type == RenderType.entityGlint()
                || type == RenderType.entityGlintDirect() || type == RenderType.armorGlint() || type == RenderType.armorEntityGlint();
    }

    /** Le masque passe devant sa propre image d'un cheveu ; trop peu pour se voir à travers un mur. */
    public static void closer() {
        RenderSystem.polygonOffset(-2f, -24f);
        RenderSystem.enablePolygonOffset();
    }

    public static void normal() {
        RenderSystem.polygonOffset(0f, 0f);
        RenderSystem.disablePolygonOffset();
    }

    /** Vrai si ce dessin remplit aussi le masque. */
    static boolean masked(VertexConsumer consumer) {
        if (consumer instanceof CrowdTargets.Twin twin) return masked(twin.zenkaismp$first()) || masked(twin.zenkaismp$second());
        return consumer instanceof CrowdTargets.Mask;
    }

    /** Le même dessin sans le masque, ou null s'il ne reste rien. */
    public static VertexConsumer bare(VertexConsumer consumer) {
        if (consumer instanceof CrowdTargets.Mask) return null;
        if (!(consumer instanceof CrowdTargets.Twin twin)) return consumer;
        VertexConsumer a = twin.zenkaismp$first(), b = twin.zenkaismp$second(), first = bare(a), second = bare(b);
        if (first == a && second == b) return consumer;
        return first == null ? second : second == null ? first : VertexMultiConsumer.create(first, second);
    }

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
        return empty >= all * EMPTY;
    }
}
