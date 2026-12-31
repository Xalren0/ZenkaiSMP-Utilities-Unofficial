package fr.zenkaismputilities.market;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Settings;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * The saved items, in config/zenkaismp_utilities-sales.json. An item is recognised by what the player sees: its type, its exact name
 * (colours, bold...), its appearance, its enchantments and its description. Hidden data (unique numbers) does not count.
 */
public final class SellRules {
    private SellRules() {}

    public static final class Look {
        public String item, name, model, enchants;
        public List<String> lore = new ArrayList<>();

        /** Emptied on every tick: the tooltip is not computed again on every frame. */
        static final Map<ItemStack, Look> CACHE = new IdentityHashMap<>();

        public static Look of(ItemStack stack) {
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
            // The first line is the name, already compared.
            for (int i = 1; i < lines.size(); i++) look.lore.add(Component.Serializer.toJson(lines.get(i)));
            return look;
        }

        private static String text(CompoundTag tag, String key) {
            Tag value = tag == null ? null : tag.get(key);
            return value == null ? "" : value.toString();
        }

        /** Same type, name and appearance: enchanting or wearing an item does not change it. */
        public boolean sameKind(Look other) {
            return Objects.equals(item, other.item) && Objects.equals(name, other.name) && Objects.equals(model, other.model);
        }

        public boolean sameName(Look other) {
            return Objects.equals(item, other.item) && Objects.equals(name, other.name)
                    && Objects.equals(model, other.model) && Objects.equals(enchants, other.enchants);
        }
    }

    public static final class Rule {
        public Look look;
        /** Number of items in one listing, and its price. */
        public int lot;
        public long price;
        public boolean useLore = true;
        /** For the icon only. */
        public String icon;
        /** Lots chosen on screen, not saved. */
        public transient int chosen;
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

    /** List left by the former mod identifier: read once, never modified. */
    private static Path oldFile() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.OLD_ID + "-sales.json");
    }

    public static List<Rule> get() {
        if (instance == null) {
            Path file = Files.exists(file()) ? file() : oldFile();
            if (Files.exists(file)) {
                try {
                    instance = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
                } catch (Exception e) {
                    ZenkaiSMPUtilities.LOGGER.warn("Cannot read {}", file, e);
                    try {
                        // Copied and not moved: without a file, the former prices would come back at the next launch.
                        Files.copy(file, file.resolveSibling(ZenkaiSMPUtilities.ID + "-sales.bad"),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {
                    }
                }
            }
            if (instance == null) instance = new Data();
            if (instance.rules == null) instance.rules = new ArrayList<>();
            // An incomplete row must never sell anything.
            instance.rules.removeIf(r -> r == null || r.look == null || r.look.item == null || r.look.name == null
                    || r.look.lore == null || r.lot < 1 || r.price < 1 || r.price > SellLogic.MAX_PRICE);
        }
        return instance.rules;
    }

    static void store() {
        get();
        Settings.write(file(), GSON.toJson(instance));
    }

    /** Saves the item, or updates the price when it is already saved for this lot. */
    public static boolean define(ItemStack stack, int lot, long price) {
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

    public static void clear() {
        get().clear();
        store();
    }
}
