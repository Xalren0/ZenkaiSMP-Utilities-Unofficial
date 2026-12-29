package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Timerift terminée, puis arrivée au spawn après /exit : faux chargement et retour à la warp. */
public final class Rift {
    private Rift() {}

    private static final RiftLogic LOGIC = new RiftLogic();
    private static ClientLevel level, spawnLevel;
    private static Vec3 position, spawn;
    /** Dernière fois que le joueur a bougé. */
    private static long movedAt;

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        Settings s = Settings.get();
        String open = s.riftPopup ? RiftLogic.opened(event.getMessage().getString()) : null;
        if (open != null) RiftCall.opened(open);
        RiftLogic.Travel travel = RiftLogic.travel(event.getMessage().getString());
        if (travel != null) {
            LOGIC.answer(travel, now());
            MoneyTrip.answer(travel);
        }
        if (!s.riftReturn || !RiftLogic.isCleared(event.getMessage().getString())) return;
        if (s.riftAutoExit) LOGIC.cleared(now(), s.riftExitDelayMs);
        else LOGIC.cleared(now());
    }

    /** Commande envoyée par le joueur ou par nous. */
    public static void sent(String command) {
        if (!command.equals("exit")) return;
        if (Settings.get().riftReturn) LOGIC.left(now());
    }

    /** Seules les /warp répondent par « Teleporting to... » : une autre commande choisie par le joueur n'est envoyée qu'une fois. */
    private static boolean answers() {
        String command = Settings.get().riftCommand.trim();
        return command.startsWith("/warp ") || command.startsWith("warp ");
    }

    /** Du /exit à l'arrivée : une touche encore tenue après le combat annulerait la téléportation. */
    static boolean still() {
        return LOGIC.still(now());
    }

    /** Retour en cours, masque compris. */
    static boolean busy() {
        return LOGIC.covering(now());
    }

    private static boolean far(ClientLevel a, Vec3 from, ClientLevel b, Vec3 to) {
        return a != b || from.distanceToSqr(to) > 64 * 64;
    }

    /** Appelé avant chaque image : le spawn est masqué avant d'avoir été dessiné. */
    public static void frame() {
        Minecraft mc = Minecraft.getInstance();
        // Déconnexion ou retour au menu : le masque ne doit pas rester.
        if (mc.screen instanceof DisconnectedScreen || (mc.level == null && mc.screen instanceof TitleScreen)) {
            LOGIC.cancel();
        }
        if (mc.player == null || mc.level == null) return;
        Settings s = Settings.get();
        long now = now();
        Vec3 here = mc.player.position();
        boolean moved = level != null && far(level, position, mc.level, here);
        if (position == null || level != mc.level || position.distanceToSqr(here) > 1.0e-6) movedAt = now;
        level = mc.level;
        position = here;

        boolean dead = mc.player.isDeadOrDying();
        // À zéro au moment même de la victoire : le retour attend que le joueur soit debout, il n'est plus oublié.
        if (dead && !LOGIC.fresh(now) || !s.riftReturn) LOGIC.cancel();
        if (moved) {
            if (!LOGIC.waiting(now)) LOGIC.teleport(now, s.riftDelay());
            else if (far(spawnLevel, spawn, mc.level, here)) {
                if (answers() && LOGIC.unanswered()) {
                    // /exit a mis plus longtemps que notre demande, faite depuis la timerift : on redemande d'ici.
                    spawnLevel = mc.level;
                    spawn = here;
                    LOGIC.askSoon(now);
                } else LOGIC.arrived(now);
            }
        }
        if (dead) return;

        if (LOGIC.shouldExit(now)) mc.player.connection.sendCommand("exit");
        if (answers() && Busy.quick() && LOGIC.shouldRetry(now, now - movedAt)) warp(mc);

        // On attend seulement que le terrain soit chargé, sinon la position n'est pas encore la bonne.
        if (LOGIC.shouldFire(now, !(mc.screen instanceof ReceivingLevelScreen) && Busy.quick(), now - movedAt)) {
            spawnLevel = mc.level;
            spawn = here;
            warp(mc);
        }
    }

    static void warp(Minecraft mc) {
        String command = Settings.get().riftCommand.trim();
        if (command.startsWith("/")) command = command.substring(1);
        mc.player.connection.sendCommand(command);
    }

    private static void cover(GuiGraphics g) {
        if (!Settings.get().riftBlack) return;
        long now = now();
        double alpha = LOGIC.alpha(now);
        if (alpha > 0) FakeLoading.draw(g, LOGIC.progress(now), alpha);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHud(RenderGuiEvent.Post event) {
        cover(event.getGuiGraphics());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreen(ScreenEvent.Render.Post event) {
        // Échap, la mort et les messages de déconnexion restent utilisables.
        if (event.getScreen() instanceof PauseScreen || event.getScreen() instanceof DeathScreen || event.getScreen() instanceof DisconnectedScreen) return;
        cover(event.getGuiGraphics());
    }
}
