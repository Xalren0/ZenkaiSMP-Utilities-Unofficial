package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Gives the server's night vision (/nv) back after a teleport. Off by default (ItemSettings.nightKeep). */
public final class NightKeep {
    private NightKeep() {}

    private static final String COMMAND = "nv";
    /** Farther than this in one tick, it is a teleport. */
    private static final double JUMP = 32;
    private static final NightLogic LOGIC = new NightLogic();
    private static LocalPlayer known;
    private static Vec3 last;
    private static boolean ours;

    /** Command sent, by the player or by us. */
    public static void sent(String command) {
        if (!ours && command.equals(COMMAND)) LOGIC.typed();
    }

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !Settings.get().item.nightKeep) return;
        long now = System.nanoTime() / 1_000_000L;
        Vec3 here = player.position();
        if (player != known || last.distanceToSqr(here) > JUMP * JUMP) LOGIC.moved(now);
        known = player;
        last = here;
        boolean on = player.hasEffect(MobEffects.NIGHT_VISION);
        // The server only announces the command to the players who have it.
        boolean free = !on && !Rift.busy() && Busy.settled() && !Busy.now(mc)
                && player.connection.getCommands().getRoot().getChild(COMMAND) != null;
        if (!LOGIC.ask(now, on, free)) return;
        ours = true;
        try {
            player.connection.sendCommand(COMMAND);
        } finally {
            ours = false;
        }
    }
}
