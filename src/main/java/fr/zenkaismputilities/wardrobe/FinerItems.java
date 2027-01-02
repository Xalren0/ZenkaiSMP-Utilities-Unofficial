package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ModelEvent;

/**
 * Weapons, tools, hats and accessories of the server in HD. The pack built into ZenkaiExtra goes above the resources of every mod, so
 * their files cannot be replaced: finer_items.txt says which of our models stands for which server model. The game bakes both, and the
 * item renderer swaps them.
 */
public final class FinerItems {
    private FinerItems() {}

    private static final String LIST = "/assets/" + ZenkaiSMPUtilities.ID + "/finer_items.txt";
    /** Server model, then ours. */
    private static final Map<ResourceLocation, ResourceLocation> NAMES = load();
    /** Server models met while baking, on the loading thread. */
    private static final Map<BakedModel, ResourceLocation> MET = Collections.synchronizedMap(new IdentityHashMap<>());
    /** Baked models by identity: one lookup per item drawn. Never changed once published. */
    private static volatile Map<BakedModel, BakedModel> ready = Map.of();

    private static Map<ResourceLocation, ResourceLocation> load() {
        Map<ResourceLocation, ResourceLocation> names = new HashMap<>();
        try (InputStream in = FinerItems.class.getResourceAsStream(LIST);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int at = line.indexOf('=');
                if (at < 0 || line.startsWith("#")) continue;
                names.put(new ResourceLocation(line.substring(0, at).trim()),
                        new ResourceLocation(ZenkaiSMPUtilities.ID, "item/" + line.substring(at + 1).trim()));
            }
        } catch (IOException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("List of HD items unavailable, the server's own models stay", e);
        }
        return Map.copyOf(names);
    }

    /** Resources are loading: our models join the others. */
    public static void onModels(ModelEvent.RegisterAdditional event) {
        MET.clear();
        NAMES.values().forEach(event::register);
    }

    /** The game baked this model for an item with several looks. */
    public static void baked(ResourceLocation name, BakedModel model) {
        ResourceLocation ours = NAMES.get(name);
        if (ours != null && model != null) MET.put(model, ours);
    }

    public static void onBaked(ModelEvent.BakingCompleted event) {
        Map<BakedModel, BakedModel> pairs = new IdentityHashMap<>();
        BakedModel missing = event.getModelManager().getMissingModel();
        synchronized (MET) {
            MET.forEach((server, name) -> {
                BakedModel ours = event.getModels().get(name);
                if (ours != null && ours != missing) pairs.put(server, ours);
            });
            MET.clear();
        }
        ready = pairs;
        ZenkaiSMPUtilities.LOGGER.info("HD items: {} of {}", pairs.size(), NAMES.size());
    }

    /** Our model in place of the server's, or null. */
    public static BakedModel of(BakedModel server) {
        return Settings.get().wardrobe.armorsHd ? ready.get(server) : null;
    }
}
