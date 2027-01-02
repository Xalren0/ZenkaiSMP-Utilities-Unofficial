package fr.zenkaismputilities.emote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** The animations: ours, and those of the server, read from DragonMineZ on the PC of the player and never copied into the mod. */
final class Clips {
    private Clips() {}

    private static final String[] SERVER = {"ki", "skp", "movement", "evs", "transf"};
    private static Map<String, Clip> ours, server;

    /** Resource packs changed. */
    static void forget() {
        ours = server = null;
    }

    static Clip ours(String name) {
        if (ours == null) ours = read(new ResourceLocation(ZenkaiSMPUtilities.ID, "emotes/emotes.json"));
        return ours.get(name);
    }

    static Clip server(String name) {
        if (server == null) {
            server = new HashMap<>();
            for (String file : SERVER) server.putAll(read(new ResourceLocation("dragonminez", "animations/entity/races/" + file + ".animation.json")));
        }
        return server.get(name);
    }

    private static Map<String, Clip> read(ResourceLocation file) {
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            JsonObject json = JsonParser.parseReader(in).getAsJsonObject();
            return Clip.read(json);
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Animations not readable: {}", file, e);
            return Map.of();
        }
    }
}
