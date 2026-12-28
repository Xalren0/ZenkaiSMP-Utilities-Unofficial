package fr.zenkaismputilities;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Les objets consignés, dans config/zenkaismp_utilities-sales.json. Un objet est reconnu à ce que le joueur
 * voit : son type, son nom exact (couleurs, gras...), son apparence, ses enchantements et sa
 * description. Les données cachées (numéros uniques) ne comptent pas.
 */
final class SellRules {
    private SellRules() {}

    static final class Look {
        String item, name, model, enchants;
        List<String> lore = new ArrayList<>();

        /** Vidé à chaque tick : l'infobulle n'est pas recalculée à chaque image. */
        static final Map<ItemStack, Look> CACHE = new IdentityHashMap<>();

        static Look of(ItemStack stack) {
            return CACHE.computeIfAbsent(stack, Look::read);
        }

        private static Look read(ItemStack stack) {
            Look look = new Look();
            look.item = String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            look.name = Component.Serializer.toJson(stack.getHoverName());
            CompoundTag tag = stack.getTag();
            look.model = text(tag, "CustomModelData");
            look.enchants = text(tag, "Enchantments") + text(tag, "StoredEnchantments");
            List<Component> lines = stack.getTooltipLines(Minecraft.getInstance().player,
                    TooltipFlag.Default.NORMAL);
            // La première ligne est le nom, déjà comparé.
            for (int i = 1; i < lines.size(); i++) look.lore.add(Component.Serializer.toJson(lines.get(i)));
            return look;
        }

        private static String text(CompoundTag tag, String key) {
            Tag value = tag == null ? null : tag.get(key);
            return value == null ? "" : value.toString();
        }

        /** Même type, nom et apparence : enchanter ou user un objet ne le change pas. */
        boolean sameKind(Look other) {
            return Objects.equals(item, other.item) && Objects.equals(name, other.name) && Objects.equals(model, other.model);
        }

        boolean sameName(Look other) {
            return Objects.equals(item, other.item) && Objects.equals(name, other.name)
                    && Objects.equals(model, other.model) && Objects.equals(enchants, other.enchants);
        }
    }

    static final class Rule {
        Look look;
        /** Quantité d'objets dans une mise en vente, et son prix. */
        int lot;
        long price;
        boolean useLore = true;
        /** Pour l'icône seulement. */
        String icon;
        /** Lots choisis à l'écran, non enregistré. */
        transient int chosen;
        private transient ItemStack stack;

        boolean matches(Look other) {
            return look.sameName(other) && (!useLore || look.lore.equals(other.lore));
        }

        ItemStack stack() {
            if (stack == null) {
                try {
                    stack = ItemStack.of(TagParser.parseTag(icon));
                } catch (Exception e) {
                    stack = ItemStack.EMPTY;
                }
            }
            return stack;
        }
    }

    static final class Data {
        List<Rule> rules = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data instance;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + "-sales.json");
    }

    /** Liste laissée par l'ancien identifiant du mod : lue une fois, jamais modifiée. */
    private static Path oldFile() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.OLD_ID + "-sales.json");
    }

    static List<Rule> get() {
        if (instance == null) {
            Path file = Files.exists(file()) ? file() : oldFile();
            if (Files.exists(file)) {
                try {
                    instance = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
                } catch (Exception e) {
                    ZenkaiSMPUtilities.LOGGER.warn("Cannot read {}", file, e);
                    try {
                        // Copié et non déplacé : sans fichier, les anciens prix reviendraient au lancement suivant.
                        Files.copy(file, file.resolveSibling(ZenkaiSMPUtilities.ID + "-sales.bad"),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {
                    }
                }
            }
            if (instance == null) instance = new Data();
            if (instance.rules == null) instance.rules = new ArrayList<>();
            // Une ligne incomplète ne doit jamais rien vendre.
            instance.rules.removeIf(r -> r == null || r.look == null || r.look.item == null || r.look.name == null
                    || r.look.lore == null || r.lot < 1 || r.price < 1 || r.price > SellLogic.MAX_PRICE);
        }
        return instance.rules;
    }

    static void store() {
        get();
        Settings.write(file(), GSON.toJson(instance));
    }

    /** Consigne l'objet, ou met à jour le prix s'il l'est déjà pour ce lot. */
    static boolean define(ItemStack stack, int lot, long price) {
        if (stack.isEmpty() || lot < 1 || lot > stack.getMaxStackSize() || price < 1
                || price > SellLogic.MAX_PRICE) return false;
        Look look = Look.of(stack);
        Rule rule = null;
        for (Rule r : get()) if (r.lot == lot && r.matches(look)) rule = r;
        if (rule == null) {
            rule = new Rule();
            get().add(rule);
        }
        rule.look = look;
        rule.lot = lot;
        rule.price = price;
        rule.icon = stack.save(new CompoundTag()).toString();
        rule.stack = null;
        store();
        return true;
    }

    static void clear() {
        get().clear();
        store();
    }
}
