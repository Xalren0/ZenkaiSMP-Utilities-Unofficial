package fr.zenkaismputilities;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Liste d'objets choisis par le joueur, dans un fichier de config. Un objet est reconnu comme pour la vente. */
final class ItemList {
    static final class Rule {
        SellRules.Look look;
        /** Pour l'icône seulement. */
        String icon;
        private transient ItemStack stack;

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
    private final String name;
    /** Faux : la description ne compte pas, elle peut changer sur un même objet (compteur, niveau). */
    private final boolean exact;
    private Data data;
    /** Types d'objets de la liste : évite de lire la description de tout le reste. */
    private final Set<String> items = new HashSet<>();

    ItemList(String name, boolean exact) {
        this.name = name;
        this.exact = exact;
    }

    private Path file(String end) {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + "-" + name + end);
    }

    List<Rule> get() {
        if (data == null) {
            Path file = file(".json");
            if (Files.exists(file)) {
                try {
                    data = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
                } catch (Exception e) {
                    ZenkaiSMPUtilities.LOGGER.warn("Cannot read {}", file, e);
                    try {
                        Files.copy(file, file(".bad"), StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {
                    }
                }
            }
            if (data == null) data = new Data();
            if (data.rules == null) data.rules = new ArrayList<>();
            // Une ligne incomplète ne doit jamais rien jeter ni protéger au hasard.
            data.rules.removeIf(r -> r == null || r.look == null || r.look.item == null || r.look.name == null || r.look.model == null
                    || r.look.enchants == null || r.look.lore == null);
            index();
        }
        return data.rules;
    }

    private void index() {
        items.clear();
        for (Rule rule : data.rules) items.add(rule.look.item);
    }

    private void store() {
        index();
        Settings.write(file(".json"), GSON.toJson(data));
    }

    Rule find(ItemStack stack) {
        if (stack.isEmpty() || get().isEmpty()
                || !items.contains(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())))) return null;
        SellRules.Look look = SellRules.Look.of(stack);
        for (Rule rule : get()) if (exact ? rule.look.sameName(look) && rule.look.lore.equals(look.lore) : rule.look.sameKind(look)) return rule;
        return null;
    }

    /** Ajoute l'objet à la liste, ou l'enlève s'il y est déjà. */
    void toggle(ItemStack stack) {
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

    void remove(Rule rule) {
        get().remove(rule);
        store();
    }
}
