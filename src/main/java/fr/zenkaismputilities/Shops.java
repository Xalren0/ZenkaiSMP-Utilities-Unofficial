package fr.zenkaismputilities;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tenues vendues dans /dungeonshop et /gemshop : lues quand le joueur ouvre la boutique, et retenues pour la garde-robe.
 * Le mod n'ouvre pas la boutique et n'achète rien.
 */
public final class Shops {
    private Shops() {}

    static final String DUNGEON = "dungeonshop", GEM = "gemshop";

    /** Identifiant de la tenue, puis son prix. */
    static Map<String, String> sold(String shop) {
        return Settings.get().shopOutfits.getOrDefault(shop, Map.of());
    }

    static String title(String shop) {
        return shop.equals(DUNGEON) ? L.t("Dungeon Shop", "Boutique donjon") : L.t("Gem Shop", "Boutique gemmes");
    }

    /** « Boutique gemmes : 400 Gems », ou vide si la tenue n'y a pas été vue. */
    static String source(String outfit) {
        for (String shop : new String[]{DUNGEON, GEM}) {
            String price = sold(shop).get(outfit);
            if (price != null) return "%s: %s".formatted(title(shop), price);
        }
        return "";
    }

    /** Page du Dungeon Shop ; ses autres versions (Halloween, Xeno) ont un autre nom et sont laissées de côté. */
    public static void dungeon(Object message) {
        try {
            if (!DUNGEON.equals(Reflect.get(message, "shopId"))) return;
            Map<String, String> found = new HashMap<>();
            List<Wardrobe.Piece> outfits = outfits();
            for (Object entry : (List<?>) Reflect.get(message, "entries")) {
                String money = (String) Reflect.get(entry, "currency");
                String cost = String.format(Locale.ROOT, "%,d", (long) Reflect.get(entry, "cost"));
                add(outfits, found, (String) Reflect.get(entry, "icon"), (String) Reflect.get(entry, "name"), money.isBlank() ? cost + " Dungeon Coins" : "$" + cost);
            }
            keep(DUNGEON, found);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Dungeon shop of ZenkaiExtra not readable", e);
        }
    }

    public static void gems(Object message) {
        try {
            Map<String, String> found = new HashMap<>();
            List<Wardrobe.Piece> outfits = outfits();
            for (Object entry : (List<?>) Reflect.get(message, "prods")) {
                add(outfits, found, (String) Reflect.get(entry, "icone"), ((Component) Reflect.get(entry, "nome")).getString(),
                        String.format(Locale.ROOT, "%,d Gems", (long) Reflect.get(entry, "custo")));
            }
            keep(GEM, found);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Gem shop of ZenkaiExtra not readable", e);
        }
    }

    /** Tenues qui portent ce nom de boutique. */
    static java.util.Set<String> named(String name) {
        Map<String, String> found = new HashMap<>();
        add(outfits(), found, "", name, "");
        return found.keySet();
    }

    /** Nom écrit par le serveur : en anglais, ou dans la langue du jeu. */
    static boolean sameItem(ItemStack stack, String name) {
        String english = english().get(stack.getDescriptionId());
        return name.equalsIgnoreCase(ChatLogic.plain(stack.getHoverName().getString())) || english != null && name.equalsIgnoreCase(ChatLogic.plain(english));
    }

    /** Sans nos propres tenues : Champa reprend les objets de Beerus. */
    private static List<Wardrobe.Piece> outfits() {
        return Wardrobe.armors().stream().filter(outfit -> outfit.id().contains(":")).toList();
    }

    private static int number(String text) {
        try {
            return Math.max(0, Integer.parseInt(text));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** L'icône dit la pièce exacte ; sinon le nom, « Demon GI (Piccolo) », comme dans l'inventaire. */
    private static void add(List<Wardrobe.Piece> outfits, Map<String, String> found, String icon, String name, String price) {
        int hash = icon.indexOf('#');
        ResourceLocation item = ResourceLocation.tryParse(hash > 0 ? icon.substring(0, hash) : icon);
        int model = hash > 0 ? number(icon.substring(hash + 1).strip()) : 0;
        String plain = ChatLogic.plain(name);
        for (Wardrobe.Piece outfit : outfits) {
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
        for (Wardrobe.Piece outfit : outfits) {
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

    /** Noms anglais de DragonMineZ : la boutique écrit les siens en anglais, quelle que soit la langue du jeu. */
    private static Map<String, String> english() {
        if (english != null) return english;
        english = new HashMap<>();
        for (Resource file : Minecraft.getInstance().getResourceManager().getResourceStack(new ResourceLocation("dragonminez", "lang/en_us.json"))) {
            try (Reader reader = file.openAsReader()) {
                new Gson().fromJson(reader, JsonObject.class).entrySet().forEach(e -> {
                    if (e.getKey().startsWith("item.") && e.getValue().isJsonPrimitive()) english.put(e.getKey(), e.getValue().getAsString());
                });
            } catch (IOException | RuntimeException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Names of DragonMineZ not readable", e);
            }
        }
        return english;
    }

    private static void keep(String shop, Map<String, String> found) {
        // Page vide ou illisible : on garde ce qui était connu.
        if (found.isEmpty() || found.equals(sold(shop))) return;
        Settings.get().shopOutfits.put(shop, found);
        Wardrobe.version++;
    }
}
