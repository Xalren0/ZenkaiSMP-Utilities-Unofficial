package fr.zenkaismputilities.item;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.market.SellRules;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;

/** List of items chosen by the player, in a config file. An item is recognised as for selling. */
public final class ItemList {
    public static final class Rule {
        SellRules.Look look;
        /** For the icon only. */
        String icon;
        /** Auto vault only: the one vault where this item goes, 0 for any. */
        int vault;
        private transient ItemStack stack;

        ItemStack stack() {
            if (stack == null) stack = SellRules.picture(icon);
            return stack;
        }
    }

    static final class Data {
        List<Rule> rules = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final String name;
    /** False: the description does not count, it may change on the same item (counter, level). */
    private final boolean exact;
    private Data data;
    /** Item types of the list: avoids reading the description of everything else. */
    private final Set<String> items = new HashSet<>();

    ItemList(String name, boolean exact) {
        this.name = name;
        this.exact = exact;
    }

    private Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + "-" + name + ".json");
    }

    public List<Rule> get() {
        if (data == null) {
            data = Disk.read(file(), text -> GSON.fromJson(text, Data.class));
            if (data == null) data = new Data();
            if (data.rules == null) data.rules = new ArrayList<>();
            // An incomplete row must never throw or protect anything at random.
            data.rules.removeIf(r -> r == null || r.look == null || r.look.item == null || r.look.name == null || r.look.model == null
                    || r.look.enchants == null || r.look.lore == null);
            for (Rule rule : data.rules) if (rule.vault < 0 || rule.vault > ItemSettings.MAX_VAULT) rule.vault = 0;
            index();
        }
        return data.rules;
    }

    private void index() {
        items.clear();
        for (Rule rule : data.rules) items.add(rule.look.item);
    }

    void store() {
        index();
        Disk.write(file(), GSON.toJson(data));
    }

    Rule find(ItemStack stack) {
        if (stack.isEmpty() || get().isEmpty()
                || !items.contains(String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem())))) return null;
        SellRules.Look look = SellRules.Look.of(stack);
        for (Rule rule : get()) if (exact ? rule.look.sameName(look) && rule.look.lore.equals(look.lore) : rule.look.sameKind(look))
            return rule;
        return null;
    }

    /** Adds the item to the list, or removes it when it is already there. */
    public void toggle(ItemStack stack) {
        if (stack.isEmpty()) return;
        Rule rule = find(stack);
        if (rule != null) {
            remove(rule);
            return;
        }
        rule = new Rule();
        rule.look = SellRules.Look.of(stack);
        rule.icon = stack.copyWithCount(1).save(new CompoundTag()).toString();
        get().add(rule);
        store();
    }

    public void remove(Rule rule) {
        get().remove(rule);
        store();
    }
}
