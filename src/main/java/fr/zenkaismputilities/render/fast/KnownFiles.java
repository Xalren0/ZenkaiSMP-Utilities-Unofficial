package fr.zenkaismputilities.render.fast;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** DragonMineZ looks for its skin textures in all the packs on every frame. The answer is kept until the next reload. */
public final class KnownFiles {
    private static final Map<ResourceLocation, Optional<Resource>> FOUND = new HashMap<>();

    private KnownFiles() {}

    /** Game thread only. */
    public static Optional<Resource> get(ResourceManager manager, ResourceLocation at) {
        Optional<Resource> known = FOUND.get(at);
        if (known == null) FOUND.put(at, known = manager.getResource(at));
        return known;
    }

    public static void forget() {
        FOUND.clear();
    }
}
