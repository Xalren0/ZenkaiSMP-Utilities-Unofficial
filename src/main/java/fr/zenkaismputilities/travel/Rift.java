package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.Settings;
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

/** Time rift finished, then arrival at spawn after /exit: fake loading and return to the warp. */
public final class Rift {
    private Rift() {}

    private static final RiftLogic LOGIC = new RiftLogic();
    private static ClientLevel level, spawnLevel;
    private static Vec3 position, spawn;
    /** Last time the player moved. */
    private static long movedAt;
    /** Our own request is being sent: it is not a choice of the player. */
    private static boolean ours;

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        Settings s = Settings.get();
        String open = s.travel.riftPopup ? RiftLogic.opened(event.getMessage().getString()) : null;
        if (open != null) RiftCall.opened(open);
        RiftLogic.Travel travel = RiftLogic.travel(event.getMessage().getString());
        if (travel != null) {
            LOGIC.answer(travel, now());
            MoneyTrip.answer(travel);
        }
        if (!s.travel.riftReturn || !RiftLogic.isCleared(event.getMessage().getString())) return;
        if (s.travel.riftAutoExit) LOGIC.cleared(now(), s.travel.riftExitDelayMs);
        else LOGIC.cleared(now());
    }

    /** Command sent by the player or by us. */
    public static void sent(String command) {
        if (ours || !Settings.get().travel.riftReturn) return;
        if (command.equals("exit")) LOGIC.left(now());
        else if (RiftLogic.travels(command)) LOGIC.elsewhere(now());
    }

    /** Only /warp commands answer "Teleporting to...": another command chosen by the player is only sent once. */
    private static boolean answers() {
        String command = Settings.get().travel.riftCommand.trim();
        return command.startsWith("/warp ") || command.startsWith("warp ");
    }

    /** From /exit to the arrival: a key still held after the fight would cancel the teleport. */
    static boolean still() {
        return LOGIC.still(now());
    }

    /** Return in progress, mask included. */
    static boolean busy() {
        return LOGIC.covering(now());
    }

    private static boolean far(ClientLevel a, Vec3 from, ClientLevel b, Vec3 to) {
        return a != b || from.distanceToSqr(to) > 64 * 64;
    }

    /** Called before each frame: the spawn is hidden before it has been drawn. */
    public static void frame() {
        Minecraft mc = Minecraft.getInstance();
        // Disconnection or return to the menu: the mask must not stay.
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
        // At zero at the very moment of the victory: the return waits for the player to be up, it is no longer forgotten.
        if (dead && !LOGIC.fresh(now) || !s.travel.riftReturn) LOGIC.cancel();
        if (moved) {
            if (!LOGIC.waiting(now)) LOGIC.teleport(now, s.travel.riftDelay());
            else if (far(spawnLevel, spawn, mc.level, here)) {
                if (answers() && LOGIC.unanswered()) {
                    // /exit took longer than our request, made from the time rift: it is requested again from here.
                    spawnLevel = mc.level;
                    spawn = here;
                    LOGIC.askSoon(now);
                } else LOGIC.arrived(now);
            }
        }
        if (dead) return;

        if (LOGIC.shouldExit(now)) mc.player.connection.sendCommand("exit");
        if (answers() && Busy.quick() && LOGIC.shouldRetry(now, now - movedAt)) warp(mc);

        // We only wait for the terrain to be loaded, otherwise the position is not the right one yet.
        if (LOGIC.shouldFire(now, !(mc.screen instanceof ReceivingLevelScreen) && Busy.quick(), now - movedAt)) {
            spawnLevel = mc.level;
            spawn = here;
            warp(mc);
        }
    }

    static void warp(Minecraft mc) {
        String command = Settings.get().travel.riftCommand.trim();
        if (command.startsWith("/")) command = command.substring(1);
        ours = true;
        try {
            mc.player.connection.sendCommand(command);
        } finally {
            ours = false;
        }
    }

    private static void cover(GuiGraphics g) {
        if (!Settings.get().travel.riftBlack) return;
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
        // Escape, death and disconnection messages stay usable.
        if (event.getScreen() instanceof PauseScreen || event.getScreen() instanceof DeathScreen
                || event.getScreen() instanceof DisconnectedScreen)
            return;
        cover(event.getGuiGraphics());
    }
}
