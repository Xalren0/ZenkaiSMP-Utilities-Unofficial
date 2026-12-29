package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Rend la vision nocturne du serveur (/nv) après une téléportation. Désactivé par défaut (Settings.nightKeep). */
public final class NightKeep {
    private NightKeep() {}

    private static final String COMMAND = "nv";
    /** Plus loin en un tick, c'est une téléportation. */
    private static final double JUMP = 32;
    private static final NightLogic LOGIC = new NightLogic();
    private static LocalPlayer known;
    private static Vec3 last;
    private static boolean ours;

    /** Commande envoyée, par le joueur ou par nous. */
    public static void sent(String command) {
        if (!ours && command.equals(COMMAND)) LOGIC.typed();
    }

    static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !Settings.get().nightKeep) return;
        long now = System.nanoTime() / 1_000_000L;
        Vec3 here = player.position();
        if (player != known || last.distanceToSqr(here) > JUMP * JUMP) LOGIC.moved(now);
        known = player;
        last = here;
        boolean on = player.hasEffect(MobEffects.NIGHT_VISION);
        // Le serveur n'annonce la commande qu'aux joueurs qui l'ont.
        boolean free = !on && !Rift.busy() && Busy.settled() && !Busy.now(mc) && player.connection.getCommands().getRoot().getChild(COMMAND) != null;
        if (!LOGIC.ask(now, on, free)) return;
        ours = true;
        try {
            player.connection.sendCommand(COMMAND);
        } finally {
            ours = false;
        }
    }
}
