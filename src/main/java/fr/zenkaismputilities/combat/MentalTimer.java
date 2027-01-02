package fr.zenkaismputilities.combat;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.travel.MoneyTrip;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;

/** Cooldown of the ZenkaiExtra mental training, stored with the fight ones for the same banner (FightAlert). */
public final class MentalTimer {
    private MentalTimer() {}

    /** Measured in game from the entry into the black void; the time later sent by the server replaces it. */
    private static final long WAIT_MS = 5 * 60_000L;
    private static Method session;
    private static boolean broken;

    public static void entered() {
        Settings.get().combat.fightReady.put(FightLogic.MENTAL, System.currentTimeMillis() + WAIT_MS);
        FightAlert.forget(FightLogic.MENTAL);
    }

    /** End time according to the server; 0: no cooldown in progress. */
    public static void server(long until) {
        Map<String, Long> ready = Settings.get().combat.fightReady;
        if (until > System.currentTimeMillis()) ready.put(FightLogic.MENTAL, until);
        else if (until == 0 && !inside()) ready.remove(FightLogic.MENTAL);
    }

    // ------------------------------------------------------------------ automatic restart

    private static final String TRAINING = "com.nonopichy.yggdrasilremake.client.zenkai.treinoimagem.";
    private enum Step { NONE, WAIT, SOON, MENU, SENT }

    /** Quiet time required before the warning, time left to refuse, then expected server answer. */
    private static final long CALM_MS = 5_000, SOON_MS = 5_000, ANSWER_MS = 6_000;
    private static Step step = Step.NONE;
    private static long since;
    private static boolean ours;

    /** Start requested by the player in the server menu. */
    public static void chosen(List<String> foes, String level) {
        if (ours) return;
        Settings s = Settings.get();
        s.combat.mentalFoes = new ArrayList<>(foes);
        s.combat.mentalLevel = level == null ? "" : level;
    }

    /** The wait is just over. */
    static void due() {
        if (Settings.get().combat.mentalAgain) next(Step.WAIT);
    }

    public static void stop() {
        step = Step.NONE;
    }

    private static void next(Step wanted) {
        step = wanted;
        since = System.currentTimeMillis();
    }

    /** Never during a fight, a dungeon, a time rift, a teleport, a menu or an arrival in a lobby. */
    private static boolean free(Minecraft mc) {
        return Popup.room(mc) && mc.getOverlay() == null && !Busy.now(mc) && Busy.settled() && MoneyTrip.idle() && !inside()
                && Announce.sinceHit() > CALM_MS;
    }

    public static void tick(Minecraft mc) {
        if (step == Step.NONE) return;
        long spent = System.currentTimeMillis() - since;
        if (!Settings.get().combat.mentalAgain) step = Step.NONE;
        if (mc.player == null || mc.level == null) {
            if (step != Step.WAIT) step = Step.NONE;
            return;
        }
        switch (step) {
            case WAIT -> {
                if (inside() || spent > FightLogic.LATE_MS) step = Step.NONE;
                else if (free(mc)) {
                    Quick.say(L.t("Mental training is ready: it starts again in 5 seconds."), Quick.MENTAL);
                    next(Step.SOON);
                }
            }
            case SOON -> {
                // A hit, a menu or a departure meanwhile: wait for quiet again.
                if (!free(mc)) next(Step.WAIT);
                else if (spent >= SOON_MS) {
                    next(Step.MENU);
                    mc.player.connection.sendCommand(FightLogic.MENTAL);
                }
            }
            case MENU -> {
                // The server menu opens as usual, then the last choice is confirmed.
                if (mc.screen != null && mc.screen.getClass().getName().equals(TRAINING + "TelaTreinoImagem")) {
                    if (Settings.get().combat.mentalFoes.isEmpty()) step = Step.NONE;
                    else start();
                } else if (spent > ANSWER_MS) step = Step.NONE;
            }
            // Refused: the server menu stays open with its reason, we do not insist.
            default -> {
                if (inside() || spent > ANSWER_MS) step = Step.NONE;
            }
        }
    }

    private static void start() {
        Settings s = Settings.get();
        next(Step.SENT);
        try {
            Method begin = Class.forName(TRAINING + "ClientTreinoImagem").getDeclaredMethod("comecar", List.class, String.class);
            begin.setAccessible(true);
            ours = true;
            begin.invoke(null, List.copyOf(s.combat.mentalFoes), s.combat.mentalLevel);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            step = Step.NONE;
            ZenkaiSMPUtilities.LOGGER.warn("Mental training not restarted", e);
        } finally {
            ours = false;
        }
    }

    /** Still training, cutscenes included: the banner waits for the exit. */
    public static boolean inside() {
        if (broken) return false;
        try {
            if (session == null)
                session = Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.treinoimagem.TreinoResumo").getMethod("emSessao");
            return (boolean) session.invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            return false;
        }
    }
}
