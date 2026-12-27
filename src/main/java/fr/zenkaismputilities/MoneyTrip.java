package fr.zenkaismputilities;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Money Tournament de nouveau disponible : question au milieu de l'écran, ou téléportation automatique vers son PNJ.
 * Le serveur annule une téléportation si le joueur bouge pendant 3 secondes : ses touches de marche sont donc coupées un peu
 * avant, jusqu'à l'arrivée ou l'annulation.
 */
public final class MoneyTrip {
    private MoneyTrip() {}

    static final String NPC = "money tournament";
    private enum Step { NONE, WAIT, STILL, ASKED, TRAVEL }

    /** Le dernier coup doit dater un peu : un menu qui s'ouvre en plein combat serait mortel. */
    private static final long CALM_MS = 3_000;
    /** Durées maximales : au-delà, le joueur retrouve ses touches quoi qu'il arrive. */
    private static final long STILL_MS = 4_000, ANSWER_MS = 5_000, TRAVEL_MS = 20_000, BLIND_MS = 5_000;
    /** Ticks d'immobilité avant la demande. */
    private static final int STILL = 10;

    private static Step step = Step.NONE;
    private static long since;
    private static int still;
    private static Vec3 last, from;
    private static ClientLevel level;

    /** Les coups ne sont surveillés que si on en a besoin. */
    static boolean watching() {
        if (step == Step.WAIT) return true;
        Settings s = Settings.get();
        Long ready = s.fightPopup || s.fightTravel ? s.fightReady.get(FightLogic.MONEY) : null;
        return ready != null && ready - System.currentTimeMillis() < 10_000;
    }

    /** L'attente vient de finir. */
    static void due() {
        Settings s = Settings.get();
        if (s.fightPopup || s.fightTravel) next(Step.WAIT);
    }

    /** Un combat commence, ou l'option vient d'être coupée. */
    static void stop() {
        step = Step.NONE;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MoneyScreen) mc.setScreen(null);
    }

    private static void next(Step wanted) {
        step = wanted;
        since = System.currentTimeMillis();
    }

    /** Depuis la question, ou tout seul. */
    static void go() {
        next(Step.STILL);
        still = 0;
        last = null;
    }

    static void tick(Minecraft mc) {
        if (step == Step.NONE) return;
        if (mc.player == null || mc.level == null) {
            // Changement de lobby pendant le voyage : le nouveau monde n'est pas encore là.
            if (step != Step.WAIT && step != Step.TRAVEL) step = Step.NONE;
            return;
        }
        Settings s = Settings.get();
        long now = System.currentTimeMillis(), spent = now - since;
        Vec3 here = mc.player.position();
        switch (step) {
            case WAIT -> {
                if (spent > FightLogic.LATE_MS || !s.fightPopup && !s.fightTravel) step = Step.NONE;
                else if (mc.screen == null && mc.getOverlay() == null && !Busy.now(mc) && Announce.sinceHit() > CALM_MS) {
                    if (s.fightTravel) {
                        Quick.say(L.t("Teleporting to the Money Tournament, do not move.", "Téléportation au Money Tournament, ne bouge pas."), Quick.TRAVEL);
                        go();
                    } else {
                        step = Step.NONE;
                        mc.setScreen(new MoneyScreen());
                    }
                }
            }
            case STILL -> {
                still = last != null && last.distanceToSqr(here) < 1.0e-4 ? still + 1 : 0;
                last = here;
                // Il bouge encore (chute, vol) : on tente quand même, le serveur décide.
                if (still < STILL && spent < STILL_MS) return;
                from = here;
                level = mc.level;
                next(Step.ASKED);
                LobbyMap.askNamed(NPC);
            }
            case ASKED -> {
                if (Busy.travelling() || !Busy.knowsTravel()) next(Step.TRAVEL);
                else if (spent > ANSWER_MS) step = Step.NONE;
            }
            case TRAVEL -> {
                boolean known = Busy.knowsTravel(), arrived = !known && (mc.level != level || here.distanceToSqr(from) > 64);
                if (arrived || known && !Busy.travelling() || spent > (known ? TRAVEL_MS : BLIND_MS)) step = Step.NONE;
            }
            default -> { }
        }
    }

    private static boolean frozen() {
        return step == Step.STILL || step == Step.ASKED || step == Step.TRAVEL;
    }

    /** Avant que le jeu et DragonMineZ (vol) ne lisent les touches. */
    static void hold(Minecraft mc) {
        if (!frozen() || mc.player == null) return;
        for (KeyMapping key : new KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight,
                mc.options.keyJump, mc.options.keyShift, mc.options.keySprint}) key.setDown(false);
    }

    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (!frozen()) return;
        Input input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }
}
