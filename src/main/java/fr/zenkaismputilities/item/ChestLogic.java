package fr.zenkaismputilities.item;

import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Order of a sorted chest, and clicks to get there. Without Minecraft. */
final class ChestLogic {
    private ChestLogic() {}

    /** A stack. kind: number of the item, data included, or -1 for an empty slot. */
    record Cell(int kind, int count, int max) {
        static final Cell EMPTY = new Cell(-1, 0, 0);

        boolean empty() {
            return kind < 0;
        }
    }

    /** What is known about an item to classify it: identifier, displayed name without colour, placeable block, food. */
    record Thing(String id, String name, boolean block, boolean food) {}

    private static final Pattern NUMBER = Pattern.compile("\\d+|\\b[IVX]+\\b"),
            WEAPON = Pattern.compile("sword|dagger|scythe|staff|hammer|trident|cannon|katana|battle_axe|crossbow|(?:^|_)bow$|dark_axe|brave_|shield|power_pole"),
            ARMOR = Pattern.compile("_(?:boots|leggings|chestplate|helmet|legs|chest|head)$|elytra|scouter|pothala|cloak"),
            TOOL = Pattern.compile("_(?:pickaxe|axe|shovel|hoe)$|fishing_rod|shears|flint_and_steel|bucket|compass|clock|spyglass|radar"),
            ORE = Pattern.compile("ingot|nugget|diamond|emerald|coal|redstone|lapis|quartz|amethyst|raw_(?:iron|gold|copper)|(?:iron|gold|copper|netherite|gete)_(?:block|scrap)|_ore$|ancient_debris|scrap|glowstone");

    /**
     * Section of the item in a chest: first what matters on the server (keys, tickets, orbs, Dragon Balls, charges, senzus), then
     * equipment, then the rest.
     */
    static int shelf(Thing thing) {
        String path = thing.id().substring(thing.id().indexOf(':') + 1), name = thing.name().toLowerCase(Locale.ROOT);
        boolean ours = !thing.id().startsWith("minecraft:");
        if (path.endsWith("_key") || name.endsWith(" key")) {
            return name.contains("weapon") ? 0 : name.contains("charge") ? 1 : name.contains("crate") ? 2 : 3;
        }
        if (name.contains("ticket") || name.startsWith("claim blocks")) return 4;
        if (path.startsWith("orb_") || name.startsWith("orb:")) return 5;
        if (path.contains("dball") && !path.contains("radar") || name.contains("dragon ball (")) return 6;
        if (path.startsWith("charge_")) return 7;
        if (path.startsWith("senzu") || path.contains("capsule") || path.contains("medicine") || path.contains("might")
                || path.equals("pudding"))
            return 8;
        if (WEAPON.matcher(path).find()) return 9;
        if (ARMOR.matcher(path).find()) return 10;
        if (TOOL.matcher(path).find()) return 11;
        if (path.equals("enchanted_book")) return 12;
        if (ours && !thing.block()) return 13;
        if (ORE.matcher(path).find()) return 14;
        if (thing.food()) return 15;
        return thing.block() ? ours ? 16 : 17 : 18;
    }

    /** A set stays grouped: "Charge Crate II" before "Charge Crate X", helmet before boots. */
    static final Comparator<Thing> ORDER = Comparator.comparingInt(ChestLogic::shelf).thenComparing(thing -> sortable(piece(thing)));

    private static String piece(Thing thing) {
        if (shelf(thing) != 10) return thing.name().toLowerCase(Locale.ROOT).equals(thing.name()) ? thing.name()
                : thing.name() + ' ' + thing.id();
        String[] parts = {"_helmet", "_head", "_chestplate", "_chest", "_leggings", "_legs", "_boots"};
        for (int i = 0; i < parts.length; i++)
            if (thing.id().endsWith(parts[i])) return thing.id().substring(0, thing.id().length() - parts[i].length()) + ' ' + i;
        return thing.id();
    }

    /** Numbers and Roman numerals on four digits: 2 comes before 10. */
    static String sortable(String text) {
        Matcher number = NUMBER.matcher(text);
        StringBuilder out = new StringBuilder();
        while (number.find()) number.appendReplacement(out, String.format(Locale.ROOT, "%04d", value(number.group())));
        return number.appendTail(out).toString().toLowerCase(Locale.ROOT);
    }

    private static int value(String number) {
        if (Character.isDigit(number.charAt(0))) return number.length() > 4 ? 9999 : Integer.parseInt(number);
        int total = 0;
        for (int i = 0; i < number.length(); i++) {
            int now = digit(number.charAt(i)), next = i + 1 < number.length() ? digit(number.charAt(i + 1)) : 0;
            total += now < next ? -now : now;
        }
        return Math.max(0, total);
    }

    private static int digit(char c) {
        return c == 'I' ? 1 : c == 'V' ? 5 : 10;
    }

    /**
     * Next action on these slots: left clicks in a row, starting and ending with an empty hand. Empty when everything is sorted. rank:
     * place of each kind in the wanted order.
     */
    static int[] next(Cell[] cells, int[] rank) {
        // First complete the stacks: the last incomplete one goes into the first.
        for (int i = 0; i < cells.length; i++) {
            if (cells[i].empty() || cells[i].count() >= cells[i].max()) continue;
            for (int j = cells.length - 1; j > i; j--) {
                if (cells[j].kind() != cells[i].kind() || cells[j].count() >= cells[j].max()) continue;
                return cells[i].count() + cells[j].count() > cells[i].max() ? new int[]{j, i, j} : new int[]{j, i};
            }
        }
        // Then the first misplaced slot receives the stack that belongs there.
        for (int i = 0; i < cells.length; i++) {
            int best = i;
            for (int j = i + 1; j < cells.length; j++) if (before(cells[j], cells[best], rank)) best = j;
            if (best == i) continue;
            return cells[i].empty() ? new int[]{best, i} : new int[]{best, i, best};
        }
        return new int[0];
    }

    private static boolean before(Cell a, Cell b, int[] rank) {
        if (a.empty()) return false;
        if (b.empty()) return true;
        if (a.kind() != b.kind()) return rank[a.kind()] < rank[b.kind()];
        return a.count() > b.count();
    }
}
