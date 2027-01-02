package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.combat.FightLogic;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Money Tournament available again: question in the middle of the screen, or automatic teleport to its NPC. The server cancels a teleport
 * when the player moves during 3 seconds: their walking keys are therefore cut a little before, until the arrival or the cancellation.
 */
public final class MoneyTrip {
    private MoneyTrip() {}

    static final String NPC = "money tournament";
    private enum Step { NONE, WAIT, STILL, ASKED, TRAVEL }

    /** The last hit must be a little old: a menu opening in the middle of a fight would be deadly. */
    private static final long CALM_MS = 3_000;
    /** Longest durations: beyond them, the player gets their keys back whatever happens. */
    private static final long STILL_MS = 4_000, ANSWER_MS = 5_000, TRAVEL_MS = 20_000, BLIND_MS = 5_000;
    /** Margin after the countdown announced by the server, in case its arrival message is lost. */
    private static final long LATE_MS = 1_200;
    /** A cancelled teleport is requested again, without insisting. */
    private static final int AGAIN = 2;
    /** Ticks of stillness before the request. */
    private static final int STILL = 10;

    private static Step step = Step.NONE;
    private static long since;
    private static int still;
    private static boolean rift, held;
    /** End of the server countdown, 0 when it announced nothing. */
    private static long arrival;
    private static int again;
    private static Vec3 last, from;
    private static ClientLevel level;

    /** Hits are only watched when needed. */
    public static boolean watching() {
        if (step == Step.WAIT) return true;
        Settings s = Settings.get();
        Long ready = s.combat.fightPopup || s.combat.fightTravel ? s.combat.fightReady.get(FightLogic.MONEY) : null;
        return ready != null && ready - System.currentTimeMillis() < 10_000;
    }

    /** The wait has just ended. */
    public static void due() {
        Settings s = Settings.get();
        if (s.combat.fightPopup || s.combat.fightTravel) next(Step.WAIT);
    }

    /** A fight starts, or the option has just been turned off. */
    public static void stop() {
        step = Step.NONE;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MoneyScreen open) open.onClose();
    }

    private static void next(Step wanted) {
        step = wanted;
        since = System.currentTimeMillis();
    }

    public static boolean idle() {
        return step == Step.NONE;
    }

    /** To the time rifts, from RiftScreen. */
    public static void goRift() {
        go();
        rift = true;
    }

    /** From the question, or automatically. */
    public static void go() {
        rift = false;
        again = 0;
        begin();
    }

    private static void begin() {
        next(Step.STILL);
        arrival = 0;
        still = 0;
        last = null;
    }

    /** The server itself says when the teleport starts, ends or is cancelled: the keys follow. */
    static void answer(RiftLogic.Travel travel) {
        if (!frozen()) return;
        switch (travel.trip()) {
            case COUNT -> {
                // The player may have started it themselves during the wait: a second one is not requested.
                if (step == Step.STILL) {
                    Minecraft mc = Minecraft.getInstance();
                    from = mc.player.position();
                    level = mc.level;
                }
                next(Step.TRAVEL);
                arrival = since + travel.seconds() * 1000L + LATE_MS;
            }
            case DONE -> step = Step.NONE;
            case CANCELLED -> {
                if (step != Step.STILL && again++ < AGAIN) begin();
                else step = Step.NONE;
            }
        }
    }

    public static void tick(Minecraft mc) {
        if (step == Step.NONE) return;
        if (mc.player == null || mc.level == null) {
            // Lobby change during the travel: the new world is not there yet.
            if (step != Step.WAIT && step != Step.TRAVEL) step = Step.NONE;
            return;
        }
        Settings s = Settings.get();
        long now = System.currentTimeMillis(), spent = now - since;
        Vec3 here = mc.player.position();
        switch (step) {
            case WAIT -> {
                if (spent > FightLogic.LATE_MS || !s.combat.fightPopup && !s.combat.fightTravel) step = Step.NONE;
                else if (Popup.room(mc) && mc.getOverlay() == null && !Busy.now(mc) && Busy.settled() && Announce.sinceHit() > CALM_MS) {
                    if (s.combat.fightTravel) {
                        Quick.say(L.t("Teleporting to the Money Tournament, do not move."), Quick.TRAVEL);
                        go();
                    } else {
                        step = Step.NONE;
                        Popup.show(mc, new MoneyScreen());
                    }
                }
            }
            case STILL -> {
                still = last != null && last.distanceToSqr(here) < 1.0e-4 ? still + 1 : 0;
                last = here;
                // Still moving (fall, flight): we try anyway, the server decides.
                if (still < STILL && spent < STILL_MS) return;
                from = here;
                level = mc.level;
                next(Step.ASKED);
                if (rift) Rift.warp(mc);
                else LobbyMap.askNamed(NPC);
            }
            case ASKED -> {
                if (Busy.travelling() || !Busy.knowsTravel()) next(Step.TRAVEL);
                else if (spent > ANSWER_MS) step = Step.NONE;
            }
            case TRAVEL -> {
                boolean known = Busy.knowsTravel() && arrival == 0,
                        arrived = !known && (mc.level != level || here.distanceToSqr(from) > 64);
                if (arrived || arrival > 0 && now > arrival || known && !Busy.travelling() || spent > (known ? TRAVEL_MS : BLIND_MS))
                    step = Step.NONE;
            }
            default -> { }
        }
    }

    private static boolean frozen() {
        return step == Step.STILL || step == Step.ASKED || step == Step.TRAVEL || Rift.still();
    }

    /** Before the game and DragonMineZ (flight) read the keys. */
    public static void hold(Minecraft mc) {
        boolean now = frozen();
        // Keys given back: those the player still holds count right away, without being released first.
        if (held && !now && mc.player != null && mc.screen == null) KeyMapping.setAll();
        held = now;
        if (!now || mc.player == null) return;
        for (KeyMapping key : new KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight,
                mc.options.keyJump, mc.options.keyShift, mc.options.keySprint}) key.setDown(false);
        if (!Rift.still()) return;
        // DragonMineZ flight, dodge and dash also move the player.
        for (KeyMapping key : mc.options.keyMappings) {
            if (!key.getCategory().equals("key.categories.dragonminez")) continue;
            key.setDown(false);
            while (key.consumeClick()) { }
        }
        // The momentum left after the fight; a fall, however, is left to end.
        Vec3 motion = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(0, Math.min(0, motion.y), 0);
    }

    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (!frozen()) return;
        Input input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }
}
