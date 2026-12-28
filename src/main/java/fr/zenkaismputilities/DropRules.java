package fr.zenkaismputilities;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Objets jetés tout seuls, choisis par le joueur (config/zenkaismp_utilities-drops.json). Un objet est reconnu comme pour la vente :
 * type, nom, apparence, enchantements et description. Un objet renommé ou enchanté ne part donc pas avec les autres.
 * Le mod ne peut pas détruire un objet : seul le serveur le pourrait, et on ne lui connaît pas de commande pour ça.
 */
final class DropRules {
    private DropRules() {}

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
    private static final DropLogic.Pace PACE = new DropLogic.Pace();
    private static Data instance;
    private static int ticks;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + "-drops.json");
    }

    static List<Rule> get() {
        if (instance == null) {
            Path file = file();
            if (Files.exists(file)) {
                try {
                    instance = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
                } catch (Exception e) {
                    ZenkaiSMPUtilities.LOGGER.warn("Cannot read {}", file, e);
                    try {
                        Files.copy(file, file.resolveSibling(ZenkaiSMPUtilities.ID + "-drops.bad"), StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception ignored) {
                    }
                }
            }
            if (instance == null) instance = new Data();
            if (instance.rules == null) instance.rules = new ArrayList<>();
            // Une ligne incomplète ne doit jamais rien jeter.
            instance.rules.removeIf(r -> r == null || r.look == null || r.look.item == null || r.look.name == null || r.look.model == null
                    || r.look.enchants == null || r.look.lore == null);
        }
        return instance.rules;
    }

    private static void store() {
        Settings.write(file(), GSON.toJson(instance));
    }

    static Rule find(ItemStack stack) {
        if (stack.isEmpty() || get().isEmpty()) return null;
        SellRules.Look look = SellRules.Look.of(stack);
        for (Rule rule : get()) if (rule.look.sameName(look) && rule.look.lore.equals(look.lore)) return rule;
        return null;
    }

    /** Ajoute l'objet à la liste, ou l'enlève s'il y est déjà. */
    static void toggle(ItemStack stack) {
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

    static void remove(Rule rule) {
        get().remove(rule);
        store();
    }

    static void tick(Minecraft mc) {
        if (++ticks % DropLogic.EVERY != 0) return;
        Settings s = Settings.get();
        LocalPlayer player = mc.player;
        if (!s.dropOn || player == null || get().isEmpty()) return;
        // Menu ouvert, vente, cuisson ou voyage : les objets bougent déjà pour une autre raison.
        if (mc.screen != null || player.isSpectator() || player.isDeadOrDying() || player.containerMenu != player.inventoryMenu
                || !player.inventoryMenu.getCarried().isEmpty() || SellEngine.running() || SmeltEngine.running() || BlockEngine.running()
                || !MoneyTrip.idle() || !Busy.settled()) return;
        long now = System.currentTimeMillis();
        if (!PACE.free(now)) return;
        for (int slot = 0; slot < DropLogic.SLOTS; slot++) {
            if (!DropLogic.allowed(slot, player.getInventory().selected, s.dropBar) || find(player.getInventory().items.get(slot)) == null) continue;
            PACE.add(now);
            // Comme Ctrl + la touche Jeter sur la case.
            mc.gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId, DropLogic.menuSlot(slot), 1, ClickType.THROW, player);
            return;
        }
    }
}
