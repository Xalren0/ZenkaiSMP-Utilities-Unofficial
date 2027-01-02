package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.ModKeys;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * DragonMineZ flight that keeps its height. It goes down by itself in both modes (0.05 block per tick in combat, 0.02 in search), and in
 * search mode moving forward follows the look direction: building while looking at the ground goes down. This flight is computed here,
 * not by the server. Jumping and sneaking always climb and descend, and sprinting in search mode always follows the look direction.
 */
public final class StableFlight {
    private StableFlight() {}

    public static final int BOTH = 0, COMBAT = 1, SEARCH = 2;

    private static int lift;
    /** Turned off by the key, until the next press. */
    private static boolean paused;

    public static boolean combat() {
        return on(COMBAT);
    }

    private static boolean on(int mode) {
        Settings s = Settings.get();
        return FlightLogic.stable(s.combat.stableFlight, s.combat.stableMode, mode, s.combat.stableHold, paused,
                s.combat.stableHold && Minecraft.getInstance().screen == null && ModKeys.held(ModKeys.STABLE));
    }

    /** Key press. In hold mode, it is read directly. */
    public static void pressed(Minecraft mc) {
        Settings s = Settings.get();
        if (s.combat.stableHold || mc.player == null) return;
        if (s.combat.stableFlight) paused = !paused;
        mc.player.displayClientMessage(Ui.text(!s.combat.stableFlight ? L.t("Stable flight is off in the menu")
                : paused ? L.t("Stable flight paused") : L.t("Stable flight on")), true);
    }

    /** The option was just changed in the menu: it applies right away. */
    public static void changed() {
        paused = false;
    }

    /** Forward direction of search mode: level, except when sprinting. */
    public static Vec3 forward(LocalPlayer player, Vec3 look) {
        return on(SEARCH) && !player.isSprinting() ? Vec3.directionFromRotation(0, player.getYRot()) : look;
    }

    /** Search mode, hovering, hands off: neither descent nor bobbing. */
    public static void hover(LocalPlayer player, int hover, boolean up, boolean down) {
        if (!on(SEARCH) || up || down || hover > 0 || hover < -3) return;
        Vec3 move = player.getDeltaMovement();
        player.setDeltaMovement(move.x, 0, move.z);
    }

    /** Search mode, moving forward: DragonMineZ then ignores jump and sneak, which become the only way to change height. */
    public static void moved(LocalPlayer player, Vec3 flight, boolean restricted) {
        if (!on(SEARCH) || restricted || player.isSprinting() || flight.length() <= 0.01) {
            lift = 0;
            return;
        }
        var keys = Minecraft.getInstance().options;
        lift = FlightLogic.lift(lift, keys.keyJump.isDown(), keys.keyShift.isDown());
        if (lift != 0) player.setDeltaMovement(player.getDeltaMovement().add(0, FlightLogic.height(lift), 0));
    }
}
