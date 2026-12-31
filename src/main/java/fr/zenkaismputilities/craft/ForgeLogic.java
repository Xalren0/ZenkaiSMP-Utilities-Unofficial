package fr.zenkaismputilities.craft;

import java.util.List;
import java.util.Map;

/** Keycraft counts, without Minecraft. Everything is counted in units: a block is worth nine, as in /keyforge. */
final class ForgeLogic {
    private ForgeLogic() {}

    static final int PER_BLOCK = 9, STACK = 64;

    record Need(String item, int count) {}

    static int units(String item, int count, Map<String, String> blocks) {
        return blocks.containsKey(item) ? count : blocks.containsValue(item) ? count * PER_BLOCK : count;
    }

    /** The ingredient this item is used for: itself, or the one it is the block of; null when none. */
    static String serves(String item, List<Need> needs, Map<String, String> blocks) {
        for (Need need : needs) if (need.item.equals(item) || item.equals(blocks.get(need.item))) return need.item;
        return null;
    }

    /** Number of keys possible with these units, at most "most". */
    static int possible(List<Need> needs, Map<String, Integer> stock, int most) {
        int keys = needs.isEmpty() ? 0 : most;
        for (Need need : needs) if (need.count > 0) keys = Math.min(keys, stock.getOrDefault(need.item, 0) / need.count);
        return Math.max(0, keys);
    }

    /** The first ingredient missing for a key, and how many; null when everything is there. */
    static Need missing(List<Need> needs, Map<String, Integer> stock) {
        for (Need need : needs) {
            int have = stock.getOrDefault(need.item, 0);
            if (have < need.count) return new Need(need.item, need.count - have);
        }
        return null;
    }

    /** Keys whose materials fit in these slots, counting blocks when they exist; at least one. */
    static int batch(List<Need> needs, Map<String, String> blocks, int free, int most) {
        int best = 1;
        for (int keys = 1; keys <= most; keys++) {
            int slots = 0;
            for (Need need : needs) {
                int each = blocks.containsKey(need.item) ? PER_BLOCK : 1;
                slots += (int) Math.ceil(Math.ceil((double) need.count * keys / each) / STACK);
            }
            if (slots > free) break;
            best = keys;
        }
        return best;
    }
}
