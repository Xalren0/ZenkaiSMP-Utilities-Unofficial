package fr.zenkaismputilities;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** DragonMineZ cherche ses textures de peau dans tous les packs à chaque image. La réponse est gardée jusqu'au prochain rechargement. */
public final class KnownFiles {
    private static final Map<ResourceLocation, Optional<Resource>> FOUND = new HashMap<>();

    private KnownFiles() {}

    /** Fil du jeu seulement. */
    public static Optional<Resource> get(ResourceManager manager, ResourceLocation at) {
        Optional<Resource> known = FOUND.get(at);
        if (known == null) FOUND.put(at, known = manager.getResource(at));
        return known;
    }

    static void forget() {
        FOUND.clear();
    }
}
