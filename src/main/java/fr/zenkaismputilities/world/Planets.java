package fr.zenkaismputilities.world;

import com.google.gson.Gson;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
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
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * History of the planets destroyed by the player: one line per planet in one file per account, outside the instance, never rewritten.
 * PlanetLogic reads the chat, PlanetScreen displays.
 */
public final class Planets {
    private Planets() {}

    /** A destroyed planet. Short names: they are those of the file. */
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
    /** Goes up on each addition: the open screen knows it must compute again. */
    private static int version;

    static int version() {
        return version;
    }

    /** From the oldest to the most recent. */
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
            // A line damaged by a power cut only loses itself.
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
            // No planet for now.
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
            // The line break comes first: a cut line does not spoil the next one.
            Files.write(file(), ("\n" + GSON.toJson(e)).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception failed) {
            ZenkaiSMPUtilities.LOGGER.warn("Cannot save the planet history", failed);
        }
    }

    // ------------------------------------------------------------------ planets known by the server

    private static boolean searched;
    private static Method list, name, style, owned;
    private static Object seen;
    private static int ticks;

    public static void tick(Minecraft mc) {
        if (!Settings.get().planetTracker) return;
        add(LOGIC.expired(System.currentTimeMillis()));
        if (mc.player != null && ++ticks % 20 == 0) learn();
    }

    /** Names and looks of the planets the server sends to ZenkaiExtra, remembered to display them everywhere. */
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
                // Clan colonies cannot be destroyed.
                if ((boolean) owned.invoke(planet)) continue;
                String key = ChatLogic.plain((String) name.invoke(planet)).trim();
                if (!key.isEmpty()) Settings.get().planetStyles.put(key, (String) style.invoke(planet));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            list = null;
            ZenkaiSMPUtilities.LOGGER.warn("ZenkaiExtra planets unreadable", e);
        }
    }

    /** Icon of the planet: that of the server's GPS, or an item when its look is not known yet. */
    static String icon(String planet) {
        String look = Settings.get().planetStyles.get(planet);
        return look == null ? "minecraft:ender_pearl" : "zenkaismp:textures/galaxy/gps_d_" + look + ".png";
    }

    // ------------------------------------------------------------------ loot items

    private static final Map<String, ItemStack> ITEMS = new HashMap<>();

    /** Item from its English name in the chat; empty when not recognised. */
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

    /** Name in the game language, or that of the chat. */
    static Component itemName(String name) {
        ItemStack stack = item(name);
        return stack.isEmpty() ? Ui.text(name) : stack.getHoverName();
    }
}
