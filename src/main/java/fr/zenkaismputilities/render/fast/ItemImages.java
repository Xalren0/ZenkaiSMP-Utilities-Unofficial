package fr.zenkaismputilities.render.fast;

import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Images used by the faces of an item. The list of a model never changes: it is recognised by its ends, instead of looking at hundreds of
 * faces scattered in memory on every frame.
 */
public final class ItemImages {
    private ItemImages() {}

    private record Known(int size, BakedQuad last, TextureAtlasSprite[] sprites) {}

    private static final Map<BakedQuad, Known> ALL = new IdentityHashMap<>();
    private static final TextureAtlasSprite[] NONE = {};

    static TextureAtlasSprite[] of(List<BakedQuad> quads) {
        int size = quads.size();
        if (size == 0) return NONE;
        Known known = ALL.get(quads.get(0));
        if (known != null && known.size == size && known.last == quads.get(size - 1)) return known.sprites;
        Set<TextureAtlasSprite> found = new LinkedHashSet<>();
        for (BakedQuad quad : quads) if (quad.getVertices().length >= 32) found.add(quad.getSprite());
        TextureAtlasSprite[] sprites = found.toArray(NONE);
        if (ALL.size() > 4000) ALL.clear();
        ALL.put(quads.get(0), new Known(size, quads.get(size - 1), sprites));
        return sprites;
    }

    /** The models were loaded again. */
    public static void forget() {
        ALL.clear();
    }
}
