package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Time rift that has just opened: window in the middle of the screen, when the player is at rest. Several may open at the same second. */
public final class RiftCall {
    private RiftCall() {}

    private static final long CALM_MS = 3_000;
    /** Time to receive all the announcements of the same hour. */
    private static final long GATHER_MS = 1_000;
    private static final List<String> NAMES = new ArrayList<>();
    private static long since;

    public static boolean watching() {
        return !NAMES.isEmpty();
    }

    static void opened(String name) {
        long now = System.currentTimeMillis();
        if (now - since > RiftLogic.CALL_MS) NAMES.clear();
        since = now;
        if (!NAMES.contains(name)) NAMES.add(name);
    }

    public static void tick(Minecraft mc) {
        if (NAMES.isEmpty()) return;
        long spent = System.currentTimeMillis() - since;
        if (spent > RiftLogic.CALL_MS || !Settings.get().travel.riftPopup) {
            NAMES.clear();
            return;
        }
        if (spent < GATHER_MS || !Popup.room(mc) || mc.getOverlay() != null || !mc.isWindowActive() || Busy.now(mc) || !MoneyTrip.idle()
                || Announce.sinceHit() < CALM_MS) return;
        Popup.show(mc, new RiftScreen(String.join(", ", NAMES)));
        NAMES.clear();
    }
}
