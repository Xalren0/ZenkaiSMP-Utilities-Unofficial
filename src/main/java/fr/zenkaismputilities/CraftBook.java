package fr.zenkaismputilities;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * Recettes enregistrées par le joueur sur un établi, une liste par compte. La grille est retenue telle quelle, noms et
 * données compris : une recette propre au serveur marche aussi, et jamais un objet n'est pris pour un autre.
 */
final class CraftBook {
    private CraftBook() {}

    static final int CELLS = 9, STORAGE = 36, MAX = 60;

    /** Un ingrédient et ses cases dans la grille (0 à 8). */
    record Part(ItemStack stack, int[] cells) {}

    static final class Saved extends SmeltEngine.Entry {
        final Settings.SavedRecipe source;
        final ItemStack[] grid;
        final List<Part> parts = new ArrayList<>();
        /** Une fabrication à la fois si un ingrédient rend quelque chose (seau vide...). */
        int returned, batch = 64;

        private Saved(Settings.SavedRecipe source, ItemStack[] grid, ItemStack result) {
            super(result.copyWithCount(1), result);
            this.source = source;
            this.grid = grid;
            for (int i = 0; i < CELLS; i++) {
                ItemStack stack = grid[i];
                if (stack.isEmpty()) continue;
                batch = Math.min(batch, stack.getMaxStackSize());
                if (stack.hasCraftingRemainingItem()) returned++;
                Part part = null;
                for (Part known : parts) if (same(known.stack, stack)) part = known;
                if (part != null) parts.remove(part);
                int[] cells = part == null ? new int[1] : Arrays.copyOf(part.cells, part.cells.length + 1);
                cells[cells.length - 1] = i;
                parts.add(new Part(stack, cells));
            }
            if (returned > 0) batch = 1;
        }
    }

    private static List<Settings.SavedRecipe> from;
    private static int read = -1;
    private static List<Saved> entries = new ArrayList<>();

    static boolean same(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameTags(a, b);
    }

    private static List<Settings.SavedRecipe> list() {
        String id = Minecraft.getInstance().getUser().getProfileId().toString();
        return Settings.get().recipes.computeIfAbsent(id, k -> new ArrayList<>());
    }

    private static String write(ItemStack stack) {
        return stack.isEmpty() ? "" : stack.save(new CompoundTag()).toString();
    }

    private static ItemStack read(String text) {
        try {
            return text.isEmpty() ? ItemStack.EMPTY : ItemStack.of(TagParser.parseTag(text));
        } catch (CommandSyntaxException e) {
            return ItemStack.EMPTY;
        }
    }

    private static Saved open(Settings.SavedRecipe recipe) {
        ItemStack[] grid = new ItemStack[CELLS];
        for (int i = 0; i < CELLS; i++) {
            grid[i] = read(recipe.grid.get(i));
            // Objet disparu du jeu : la recette n'est plus faisable, mais elle reste dans les réglages.
            if (grid[i].isEmpty() && !recipe.grid.get(i).isEmpty()) return null;
        }
        ItemStack result = read(recipe.result);
        Saved saved = result.isEmpty() ? null : new Saved(recipe, grid, result);
        return saved == null || saved.parts.isEmpty() ? null : saved;
    }

    /** Neuf fois le même objet, sans passer par la liste du joueur. */
    static Saved byHand(ItemStack stack, ItemStack block) {
        ItemStack[] grid = new ItemStack[CELLS];
        Arrays.fill(grid, stack);
        return new Saved(null, grid, block);
    }

    static List<Saved> entries() {
        return entries;
    }

    static List<SmeltEngine.Entry> cards() {
        return new ArrayList<>(entries);
    }

    static int total(boolean all) {
        int total = 0;
        for (Saved saved : entries) total += all ? saved.have : saved.chosen;
        return total;
    }

    /** Relit l'inventaire, et la liste si elle a changé. */
    static void refresh() {
        List<Settings.SavedRecipe> list = list();
        if (list != from || list.size() != read) {
            from = list;
            read = list.size();
            List<Saved> fresh = new ArrayList<>();
            for (Settings.SavedRecipe recipe : list) {
                Saved saved = null;
                for (Saved known : entries) if (known.source == recipe) saved = known;
                if (saved == null) saved = open(recipe);
                if (saved != null) fresh.add(saved);
            }
            entries = fresh;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        for (Saved saved : entries) {
            saved.have = player == null ? 0 : crafts(player.getInventory(), saved);
            saved.stored = player == null || !ChestBook.any() ? 0 : withChests(player.getInventory(), saved);
            if (!BlockEngine.running()) saved.chosen = Math.min(saved.chosen, saved.have);
        }
    }

    private static int count(Inventory inventory, Predicate<ItemStack> wanted) {
        int count = 0;
        for (int i = 0; i < STORAGE; i++) if (wanted.test(inventory.getItem(i))) count += inventory.getItem(i).getCount();
        return count;
    }

    static int crafts(Inventory inventory, Saved saved) {
        int[] have = new int[saved.parts.size()], per = new int[have.length];
        for (int i = 0; i < have.length; i++) {
            Part part = saved.parts.get(i);
            have[i] = count(inventory, stack -> same(stack, part.stack));
            per[i] = part.cells.length;
        }
        return CraftLogic.crafts(have, per);
    }

    /** Fabrications possibles en ajoutant ce que contiennent les coffres choisis. */
    static int withChests(Inventory inventory, Saved saved) {
        int[] have = new int[saved.parts.size()], per = new int[have.length];
        for (int i = 0; i < have.length; i++) {
            have[i] = owned(inventory, saved.parts.get(i));
            per[i] = saved.parts.get(i).cells.length;
        }
        return CraftLogic.crafts(have, per);
    }

    /** Ce que le joueur a de cet ingrédient, sur lui et dans ses coffres. */
    static int owned(Inventory inventory, Part part) {
        return count(inventory, stack -> same(stack, part.stack)) + ChestBook.count(part.stack);
    }

    /** Plus grand lot faisable d'un coup sans que le serveur jette quoi que ce soit au sol. */
    static int batch(Inventory inventory, Saved saved, int wanted) {
        int most = Math.min(Math.min(wanted, saved.batch), crafts(inventory, saved)), free = 0, room = 0, stack = saved.result.getMaxStackSize();
        boolean reserved = FirstSlot.reserved();
        for (int i = 0; i < STORAGE; i++) {
            ItemStack item = inventory.getItem(i);
            if (item.isEmpty() && i == 0 && reserved) continue;
            if (item.isEmpty()) free++;
            else if (same(item, saved.result)) room += item.getMaxStackSize() - item.getCount();
        }
        for (; most > 0; most--) {
            int freed = 0;
            for (Part part : saved.parts) {
                // Le résultat peut aussi être un ingrédient : sa place n'est alors pas sûre.
                if (same(part.stack, saved.result)) room = 0;
                int[] stacks = new int[STORAGE];
                int n = 0;
                for (int i = 0; i < STORAGE; i++) if (same(inventory.getItem(i), part.stack)) stacks[n++] = inventory.getItem(i).getCount();
                freed += CraftLogic.freed(Arrays.copyOf(stacks, n), most * part.cells.length);
            }
            if (CraftLogic.fits(free + freed, most * saved.result.getCount(), room, stack, saved.returned)) return most;
        }
        return 0;
    }

    /** La grille de l'établi est déjà dans la liste. */
    static boolean known(CraftingMenu menu) {
        refresh();
        for (Saved saved : entries) {
            boolean equal = true;
            for (int i = 0; i < CELLS && equal; i++) equal = same(saved.grid[i], menu.getSlot(i + 1).getItem());
            if (equal) return true;
        }
        return false;
    }

    static boolean full() {
        return list().size() >= MAX;
    }

    static void save(CraftingMenu menu) {
        ItemStack result = menu.getSlot(0).getItem();
        if (result.isEmpty() || full() || known(menu)) return;
        Settings.SavedRecipe recipe = new Settings.SavedRecipe();
        recipe.result = write(result);
        for (int i = 1; i <= CELLS; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            recipe.grid.add(write(stack.isEmpty() ? stack : stack.copyWithCount(1)));
        }
        list().add(recipe);
        Settings.get().save();
        refresh();
    }

    static void delete(Saved saved) {
        list().remove(saved.source);
        Settings.get().save();
        refresh();
    }
}
