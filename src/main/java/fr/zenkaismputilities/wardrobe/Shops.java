package fr.zenkaismputilities.wardrobe;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Outfits sold in /dungeonshop and /gemshop: read when the player opens the shop, and remembered for the wardrobe. The mod does not open
 * the shop and buys nothing.
 */
public final class Shops {
    private Shops() {}

    static final String DUNGEON = "dungeonshop", GEM = "gemshop";

    /** Identifier of the outfit, then its price. */
    public static Map<String, String> sold(String shop) {
        return Settings.get().wardrobe.shopOutfits.getOrDefault(shop, Map.of());
    }

    static String title(String shop) {
        return shop.equals(DUNGEON) ? L.t("Dungeon Shop") : L.t("Gem Shop");
    }

    /** "Gem shop: 400 Gems", or empty when the outfit was not seen there. */
    static String source(String outfit) {
        for (String shop : new String[]{DUNGEON, GEM}) {
            String price = sold(shop).get(outfit);
            if (price != null) return "%s: %s".formatted(title(shop), price);
        }
        return "";
    }

    /** Page of the Dungeon Shop; its other versions (Halloween, Xeno) have another name and are left aside. */
    public static void dungeon(Object message) {
        try {
            if (!DUNGEON.equals(Reflect.get(message, "shopId"))) return;
            Map<String, String> found = new HashMap<>();
            List<WardrobeList.Piece> outfits = outfits();
            for (Object entry : (List<?>) Reflect.get(message, "entries")) {
                String money = (String) Reflect.get(entry, "currency");
                String cost = String.format(Locale.ROOT, "%,d", (long) Reflect.get(entry, "cost"));
                add(outfits, found, (String) Reflect.get(entry, "icon"), (String) Reflect.get(entry, "name"),
                        money.isBlank() ? cost + " Dungeon Coins" : "$" + cost);
            }
            keep(DUNGEON, found);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Dungeon shop of ZenkaiExtra not readable", e);
        }
    }

    public static void gems(Object message) {
        try {
            Map<String, String> found = new HashMap<>();
            List<WardrobeList.Piece> outfits = outfits();
            for (Object entry : (List<?>) Reflect.get(message, "prods")) {
                add(outfits, found, (String) Reflect.get(entry, "icone"), ((Component) Reflect.get(entry, "nome")).getString(),
                        String.format(Locale.ROOT, "%,d Gems", (long) Reflect.get(entry, "custo")));
            }
            keep(GEM, found);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Gem shop of ZenkaiExtra not readable", e);
        }
    }

    /** Outfits that carry this shop name. */
    static Set<String> named(String name) {
        Map<String, String> found = new HashMap<>();
        add(outfits(), found, "", name, "");
        return found.keySet();
    }

    /** Name written by the server: in English, or in the game language. */
    static boolean sameItem(ItemStack stack, String name) {
        String english = english().get(stack.getDescriptionId());
        return name.equalsIgnoreCase(ChatLogic.plain(stack.getHoverName().getString())) || english != null
                && name.equalsIgnoreCase(ChatLogic.plain(english));
    }

    /** Without our own outfits: Champa uses the items of Beerus. */
    private static List<WardrobeList.Piece> outfits() {
        return WardrobeList.armors().stream().filter(outfit -> outfit.id().contains(":")).toList();
    }

    private static int number(String text) {
        try {
            return Math.max(0, Integer.parseInt(text));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** The icon tells the exact piece; otherwise the name, "Demon GI (Piccolo)", as in the inventory. */
    private static void add(List<WardrobeList.Piece> outfits, Map<String, String> found, String icon, String name, String price) {
        int hash = icon.indexOf('#');
        ResourceLocation item = ResourceLocation.tryParse(hash > 0 ? icon.substring(0, hash) : icon);
        int model = hash > 0 ? number(icon.substring(hash + 1).strip()) : 0;
        String plain = ChatLogic.plain(name);
        for (WardrobeList.Piece outfit : outfits) {
            boolean same = false;
            for (ItemStack piece : outfit.armor()) {
                if (piece.isEmpty() || !ForgeRegistries.ITEMS.getKey(piece.getItem()).equals(item)) continue;
                same |= model == (piece.hasTag() ? piece.getTag().getInt("CustomModelData") : 0);
            }
            if (same) {
                found.put(outfit.id(), price);
                return;
            }
        }
        Map<String, String> english = english();
        for (WardrobeList.Piece outfit : outfits) {
            String known = english.get(outfit.icon().getDescriptionId());
            if (known == null) continue;
            PresetLogic.Name full = PresetLogic.name(ChatLogic.plain(known));
            if (PresetLogic.sameOutfit(plain, full.title() + " " + full.detail())) {
                found.put(outfit.id(), price);
                return;
            }
        }
    }

    private static Map<String, String> english;

    /** English names of DragonMineZ: the shop writes its own in English, whatever the game language. */
    private static Map<String, String> english() {
        if (english != null) return english;
        english = new HashMap<>();
        for (Resource file : Minecraft.getInstance().getResourceManager().getResourceStack(new ResourceLocation("dragonminez",
                "lang/en_us.json"))) {
            try (Reader reader = file.openAsReader()) {
                new Gson().fromJson(reader, JsonObject.class).entrySet().forEach(e -> {
                    if (e.getKey().startsWith("item.") && e.getValue().isJsonPrimitive())
                        english.put(e.getKey(), e.getValue().getAsString());
                });
            } catch (IOException | RuntimeException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Names of DragonMineZ not readable", e);
            }
        }
        return english;
    }

    private static void keep(String shop, Map<String, String> found) {
        // Empty or unreadable page: what was known is kept.
        if (found.isEmpty() || found.equals(sold(shop))) return;
        Settings.get().wardrobe.shopOutfits.put(shop, found);
        WardrobeList.changed();
    }
}
