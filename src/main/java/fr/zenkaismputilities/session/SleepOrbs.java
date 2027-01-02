package fr.zenkaismputilities.session;

import fr.zenkaismputilities.chat.ChatLogic;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Orbs gained during the sleep mode, per kind: their name carries their rank. Inventory and open vault are counted together, so an orb
 * put away is neither lost nor counted twice.
 */
public final class SleepOrbs {
    private SleepOrbs() {}

    /** A kind of orb: its name as the server writes it, TP of one (0: unknown), how many were gained. */
    static final class Kind {
        final String name;
        final double worth;
        int gained;

        private Kind(ItemStack stack) {
            name = ChatLogic.plain(stack.getHoverName().getString());
            worth = read(stack);
        }
    }

    /** All the orbs gained. */
    public static int total() {
        int total = 0;
        for (Kind kind : KINDS.values()) total += kind.gained;
        return total;
    }

    static final Map<String, Kind> KINDS = new LinkedHashMap<>();
    private static Map<String, Integer> before = new LinkedHashMap<>();
    private static AbstractContainerMenu menu;
    private static int settle;

    static void start(LocalPlayer player) {
        KINDS.clear();
        menu = null;
        tick(player);
    }

    static void tick(LocalPlayer player) {
        AbstractContainerMenu open = player.containerMenu;
        boolean other = open != menu;
        if (other) {
            menu = open;
            // The content of a menu arrives a little after it opens.
            settle = 10;
        }
        Map<String, Integer> now = new LinkedHashMap<>();
        if (open == player.inventoryMenu) for (ItemStack stack : player.getInventory().items) add(now, stack);
        else for (Slot slot : open.slots) add(now, slot.getItem());
        add(now, player.getInventory().offhand.get(0));
        add(now, open.getCarried());
        if (settle > 0) settle--;
        else now.forEach((key, count) -> KINDS.get(key).gained += Math.max(0, count - before.getOrDefault(key, 0)));
        before = now;
    }

    private static void add(Map<String, Integer> now, ItemStack stack) {
        if (stack.isEmpty() || !orb(stack)) return;
        // Same name but another description: another rank.
        CompoundTag display = stack.getTagElement("display");
        String key = stack.getHoverName().getString() + (display == null ? "" : display.getList("Lore", Tag.TAG_STRING));
        KINDS.computeIfAbsent(key, k -> new Kind(stack));
        now.merge(key, stack.getCount(), Integer::sum);
    }

    private static boolean orb(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && id.getNamespace().equals("zenkaismp") && id.getPath().startsWith("orb_");
    }

    private static double read(ItemStack stack) {
        CompoundTag display = stack.getTagElement("display");
        if (display == null) return 0;
        ListTag lines = display.getList("Lore", Tag.TAG_STRING);
        for (int i = 0; i < lines.size(); i++) {
            try {
                Component line = Component.Serializer.fromJson(lines.getString(i));
                double worth = line == null ? 0 : SleepLogic.worth(line.getString().replaceAll("§.", ""));
                if (worth > 0) return worth;
            } catch (RuntimeException e) {
                // Unreadable line: the orbs are counted without their value.
            }
        }
        return 0;
    }
}
