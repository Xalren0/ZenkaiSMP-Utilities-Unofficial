package fr.zenkaismputilities;

import com.google.gson.Gson;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Historique des planètes détruites par le joueur : une ligne par planète dans un fichier par compte, hors de l'instance,
 * jamais réécrit. PlanetLogic lit le chat, PlanetScreen affiche.
 */
public final class Planets {
    private Planets() {}

    /** Une planète détruite. Noms courts : ce sont ceux du fichier. */
    static final class Entry {
        long t;
        String p;
        int s = 100;
        Map<String, Integer> l = new LinkedHashMap<>();
    }

    private static final Gson GSON = new Gson();
    private static final PlanetLogic LOGIC = new PlanetLogic();
    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static String account;
    /** Augmente à chaque ajout : l'écran ouvert sait qu'il doit se recalculer. */
    private static int version;

    static int version() {
        return version;
    }

    /** De la plus ancienne à la plus récente. */
    static List<Entry> entries() {
        load();
        return ENTRIES;
    }

    private static Path file() {
        return Paths.get(System.getProperty("user.home"), "ZenkaiSMPUtilities", "planets-" + account + ".jsonl");
    }

    private static void load() {
        String id = Minecraft.getInstance().getUser().getProfileId().toString();
        if (id.equals(account)) return;
        account = id;
        version++;
        ENTRIES.clear();
        try {
            // Une ligne abîmée par une coupure ne fait perdre qu'elle-même.
            for (String line : new String(Files.readAllBytes(file()), StandardCharsets.UTF_8).split("\n")) {
                if (line.isBlank()) continue;
                try {
                    Entry e = GSON.fromJson(line, Entry.class);
                    if (e == null || e.p == null || e.l == null) continue;
                    e.l.values().removeIf(n -> n == null || n <= 0);
                    ENTRIES.add(e);
                } catch (RuntimeException bad) {
                    ZenkaiSMPUtilities.LOGGER.warn("Unreadable planet line skipped");
                }
            }
        } catch (NoSuchFileException e) {
            // Aucune planète pour l'instant.
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot read the planet history", e);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!Settings.get().planetTracker || !event.isSystem()) return;
        if (event instanceof ClientChatReceivedEvent.System system && system.isOverlay()) return;
        add(LOGIC.read(event.getMessage().getString(), System.currentTimeMillis()));
    }

    private static void add(PlanetLogic.Destroyed gone) {
        if (gone == null) return;
        load();
        Entry e = new Entry();
        e.t = System.currentTimeMillis();
        e.p = gone.planet();
        e.s = gone.share();
        e.l = gone.loot();
        ENTRIES.add(e);
        version++;
        try {
            Files.createDirectories(file().getParent());
            // Le retour à la ligne vient avant : une ligne coupée ne gâche pas la suivante.
            Files.write(file(), ("\n" + GSON.toJson(e)).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception failed) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot save the planet history", failed);
        }
    }

    // ------------------------------------------------------------------ planètes connues du serveur

    private static boolean searched;
    private static Method list, name, style, owned;
    private static Object seen;
    private static int ticks;

    static void tick(Minecraft mc) {
        if (!Settings.get().planetTracker) return;
        add(LOGIC.expired(System.currentTimeMillis()));
        if (mc.player != null && ++ticks % 20 == 0) learn();
    }

    /** Noms et aspects des planètes que le serveur envoie à ZenkaiExtra, retenus pour les afficher partout. */
    private static void learn() {
        if (!searched) {
            searched = true;
            try {
                Class<?> entry = Class.forName("com.nonopichy.yggdrasilremake.common.zenkai.net.GalaxyDestructiblesS2C$Entry");
                name = entry.getMethod("name");
                style = entry.getMethod("style");
                owned = entry.getMethod("conquerable");
                list = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.galaxy.ClientDestructibles").getMethod("entries");
            } catch (ReflectiveOperationException | LinkageError e) {
                list = null;
                ZenkaiSMPUtilities.LOGGER.info("ZenkaiExtra planets not found, history without their pictures");
            }
        }
        if (list == null) return;
        try {
            List<?> all = (List<?>) list.invoke(null);
            if (all == seen) return;
            seen = all;
            for (Object planet : all) {
                // Les colonies de clan ne se détruisent pas.
                if ((boolean) owned.invoke(planet)) continue;
                String key = ChatLogic.plain((String) name.invoke(planet)).trim();
                if (!key.isEmpty()) Settings.get().planetStyles.put(key, (String) style.invoke(planet));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            list = null;
            ZenkaiSMPUtilities.LOGGER.warn("ZenkaiExtra planets unreadable", e);
        }
    }

    /** Icône de la planète : celle du GPS du serveur, ou un objet si son aspect n'est pas encore connu. */
    static String icon(String planet) {
        String look = Settings.get().planetStyles.get(planet);
        return look == null ? "minecraft:ender_pearl" : "zenkaismp:textures/galaxy/gps_d_" + look + ".png";
    }

    // ------------------------------------------------------------------ objets du loot

    private static final Map<String, ItemStack> ITEMS = new HashMap<>();

    /** Objet d'après son nom anglais dans le chat ; vide s'il n'est pas reconnu. */
    static ItemStack item(String name) {
        return ITEMS.computeIfAbsent(name, key -> {
            String path = switch (key) {
                case "Redstone Dust" -> "redstone";
                case "Nether Quartz" -> "quartz";
                default -> key.startsWith("Block of ") ? key.substring(9) + "_block" : key;
            };
            ResourceLocation id = ResourceLocation.tryParse(path.toLowerCase(Locale.ROOT).replace(' ', '_'));
            return id == null || !BuiltInRegistries.ITEM.containsKey(id) ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
        });
    }

    /** Nom dans la langue du jeu, ou celui du chat. */
    static Component itemName(String name) {
        ItemStack stack = item(name);
        return stack.isEmpty() ? Ui.text(name) : stack.getHoverName();
    }
}
