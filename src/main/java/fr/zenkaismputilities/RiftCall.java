package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Timerift qui vient d'ouvrir : fenêtre au milieu de l'écran, quand le joueur est tranquille. Plusieurs peuvent ouvrir à la même seconde. */
final class RiftCall {
    private RiftCall() {}

    private static final long CALM_MS = 3_000;
    /** Le temps de recevoir toutes les annonces de la même heure. */
    private static final long GATHER_MS = 1_000;
    private static final List<String> NAMES = new ArrayList<>();
    private static long since;

    static boolean watching() {
        return !NAMES.isEmpty();
    }

    static void opened(String name) {
        long now = System.currentTimeMillis();
        if (now - since > RiftLogic.CALL_MS) NAMES.clear();
        since = now;
        if (!NAMES.contains(name)) NAMES.add(name);
    }

    static void tick(Minecraft mc) {
        if (NAMES.isEmpty()) return;
        long spent = System.currentTimeMillis() - since;
        if (spent > RiftLogic.CALL_MS || !Settings.get().riftPopup) {
            NAMES.clear();
            return;
        }
        // L'autoclick des farms s'arrête dès qu'un écran s'ouvre : on ne le coupe pas.
        if (spent < GATHER_MS || mc.screen != null || mc.getOverlay() != null || !mc.isWindowActive() || Busy.now(mc) || !MoneyTrip.idle()
                || Announce.sinceHit() < CALM_MS || FarmFocus.clicking()) return;
        mc.setScreen(new RiftScreen(String.join(", ", NAMES)));
        NAMES.clear();
    }
}
