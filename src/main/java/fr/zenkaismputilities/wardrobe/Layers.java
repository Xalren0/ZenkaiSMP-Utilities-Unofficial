package fr.zenkaismputilities.wardrobe;

import com.google.common.collect.MapMaker;
import fr.zenkaismputilities.hud.MenuTwin;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Jacket, sleeves and trouser legs of a Minecraft skin. The messages of the mod borrow their switches for a moment (Skins): without an
 * armour over them, they would blink at each message. What is drawn is the last setting that stayed still.
 */
public final class Layers {
    private Layers() {}

    /** Ticks without a change: longer than the slowest code of a message. */
    static final int STILL = 20;
    private static final Map<Player, Memory> SEEN = new MapMaker().weakKeys().makeMap();

    /** Switches of one player, read at each tick. */
    static final class Memory {
        private int last = -1, since;
        /** Everything shown until the real setting is known. */
        private int real = Skins.OUTFIT;

        void read(int parts) {
            since = parts == last ? since + 1 : 0;
            last = parts;
            if (since >= STILL || (parts & Skins.SPEAKS) == 0) real = parts & Skins.OUTFIT;
        }

        int real() {
            return real;
        }
    }

    static void read(Player player, int parts) {
        if ((parts & Skins.SPEAKS) != 0 || SEEN.containsKey(player)) SEEN.computeIfAbsent(player, key -> new Memory()).read(parts);
    }

    /** Is this layer drawn? usual: what the switches say. */
    public static boolean shown(Player player, PlayerModelPart part, boolean usual) {
        if ((part.getMask() & Skins.OUTFIT) == 0) return usual;
        Player real = MenuTwin.real(player);
        if (real == null || !Skins.speaks(real)) return usual;
        Minecraft mc = Minecraft.getInstance();
        if (real == mc.player) return mc.options.isModelPartEnabled(part);
        Memory memory = SEEN.get(real);
        return memory == null ? usual : (memory.real() & part.getMask()) != 0;
    }
}
