package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.MenuTwin;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * Display choices that follow the player: everyone who has the mod sees this character as its owner set it, and nobody else's settings
 * count. They are sent like the hidden body parts (Looks); a player who said nothing is drawn normally.
 */
public final class Traits {
    private Traits() {}

    public static final int NO_TINT = 1, NO_KAIOKEN_AURA = 2, NO_DUST = 4, NO_STONES = 8, CHAMPA = 16, HOOD_DOWN = 32, HORNS_ONLY = 64;
    /** Seven choices fit in one message. */
    static final int VALUES = 128;

    public static int mine() {
        Settings s = Settings.get();
        return (s.effects.hideKaiokenTint ? NO_TINT : 0) | (s.effects.hideKaiokenAura ? NO_KAIOKEN_AURA : 0) | (s.effects.hideAuraDust
                ? NO_DUST : 0)
                | (s.effects.hideAuraRocks ? NO_STONES : 0) | (s.wardrobe.champaSkin ? CHAMPA : 0) | (s.wardrobe.doomHoodDown
                ? HOOD_DOWN : 0) | (s.wardrobe.hornsOnly ? HORNS_ONLY : 0);
    }

    /** True when this player made at least one of these choices. */
    public static boolean any(Player player, int traits) {
        if (player == null) return false;
        Player real = MenuTwin.real(player);
        return ((real == Minecraft.getInstance().player ? mine() : Looks.traits(real)) & traits) != 0;
    }
}
