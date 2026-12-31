package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Vol de DragonMineZ qui garde sa hauteur. Il descend de lui-même dans les deux modes (0,05 bloc par tick en combat, 0,02 en
 * recherche), et en recherche avancer suit le regard : construire en regardant le sol fait descendre. Ce vol est calculé ici, pas
 * par le serveur. Sauter et s'accroupir montent et descendent toujours, et le sprint du mode recherche suit toujours le regard.
 */
public final class StableFlight {
    private StableFlight() {}

    static final int BOTH = 0, COMBAT = 1, SEARCH = 2;

    private static int lift;
    /** Coupé par la touche, jusqu'au prochain appui. */
    private static boolean paused;

    public static boolean combat() {
        return on(COMBAT);
    }

    private static boolean on(int mode) {
        Settings s = Settings.get();
        return FlightLogic.stable(s.stableFlight, s.stableMode, mode, s.stableHold, paused, s.stableHold && Minecraft.getInstance().screen == null && ClientEvents.held(ClientEvents.STABLE));
    }

    /** Appui sur la touche. En mode maintien, elle est lue directement. */
    static void pressed(Minecraft mc) {
        Settings s = Settings.get();
        if (s.stableHold || mc.player == null) return;
        if (s.stableFlight) paused = !paused;
        mc.player.displayClientMessage(Ui.text(!s.stableFlight ? L.t("Stable flight is off in the menu", "Vol stable désactivé dans le menu")
                : paused ? L.t("Stable flight paused", "Vol stable coupé") : L.t("Stable flight on", "Vol stable remis")), true);
    }

    /** L'option vient d'être changée dans le menu : elle s'applique tout de suite. */
    static void changed() {
        paused = false;
    }

    /** Direction d'avancée du mode recherche : à plat, sauf en sprint. */
    public static Vec3 forward(LocalPlayer player, Vec3 look) {
        return on(SEARCH) && !player.isSprinting() ? Vec3.directionFromRotation(0, player.getYRot()) : look;
    }

    /** Mode recherche, sur place, sans toucher à rien : ni descente ni balancement. */
    public static void hover(LocalPlayer player, int hover, boolean up, boolean down) {
        if (!on(SEARCH) || up || down || hover > 0 || hover < -3) return;
        Vec3 move = player.getDeltaMovement();
        player.setDeltaMovement(move.x, 0, move.z);
    }

    /** Mode recherche, en avançant : DragonMineZ ignore alors saut et accroupi, qui deviennent le seul moyen de changer de hauteur. */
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
