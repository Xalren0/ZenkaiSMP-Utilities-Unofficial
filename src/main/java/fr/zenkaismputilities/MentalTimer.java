package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Délai du mental training de ZenkaiExtra, rangé avec ceux des combats pour la même annonce (FightAlert). */
public final class MentalTimer {
    private MentalTimer() {}

    /** Mesuré en jeu depuis l'entrée dans le vide noir ; l'heure envoyée ensuite par le serveur la remplace. */
    private static final long WAIT_MS = 5 * 60_000L;
    private static Method session;
    private static boolean broken;

    public static void entered() {
        Settings.get().fightReady.put(FightLogic.MENTAL, System.currentTimeMillis() + WAIT_MS);
        FightAlert.forget(FightLogic.MENTAL);
    }

    /** Heure de fin selon le serveur ; 0 : aucun délai en cours. */
    public static void server(long until) {
        Map<String, Long> ready = Settings.get().fightReady;
        if (until > System.currentTimeMillis()) ready.put(FightLogic.MENTAL, until);
        else if (until == 0 && !inside()) ready.remove(FightLogic.MENTAL);
    }

    // ------------------------------------------------------------------ relancer tout seul

    private static final String TRAINING = "com.nonopichy.yggdrasilremake.client.zenkai.treinoimagem.";
    private enum Step { NONE, WAIT, SOON, MENU, SENT }

    /** Calme demandé avant de prévenir, temps laissé pour refuser, puis réponse attendue du serveur. */
    private static final long CALM_MS = 5_000, SOON_MS = 5_000, ANSWER_MS = 6_000;
    private static Step step = Step.NONE;
    private static long since;
    private static boolean ours;

    /** Départ demandé par le joueur dans le menu du serveur. */
    public static void chosen(List<String> foes, String level) {
        if (ours) return;
        Settings s = Settings.get();
        s.mentalFoes = new ArrayList<>(foes);
        s.mentalLevel = level == null ? "" : level;
    }

    /** L'attente vient de finir. */
    static void due() {
        if (Settings.get().mentalAgain) next(Step.WAIT);
    }

    static void stop() {
        step = Step.NONE;
    }

    private static void next(Step wanted) {
        step = wanted;
        since = System.currentTimeMillis();
    }

    /** Jamais pendant un combat, un donjon, une timerift, une téléportation, un menu ou une arrivée sur un lobby. */
    private static boolean free(Minecraft mc) {
        return mc.screen == null && mc.getOverlay() == null && !Busy.now(mc) && Busy.settled() && MoneyTrip.idle() && !inside()
                && Announce.sinceHit() > CALM_MS;
    }

    static void tick(Minecraft mc) {
        if (step == Step.NONE) return;
        long spent = System.currentTimeMillis() - since;
        if (!Settings.get().mentalAgain) step = Step.NONE;
        if (mc.player == null || mc.level == null) {
            if (step != Step.WAIT) step = Step.NONE;
            return;
        }
        switch (step) {
            case WAIT -> {
                if (inside() || spent > FightLogic.LATE_MS) step = Step.NONE;
                else if (free(mc)) {
                    Quick.say(L.t("Mental training is ready: it starts again in 5 seconds.", "Le mental training est prêt : il repart dans 5 secondes."), Quick.MENTAL);
                    next(Step.SOON);
                }
            }
            case SOON -> {
                // Un coup, un menu ou un départ entre-temps : on attend de nouveau le calme.
                if (!free(mc)) next(Step.WAIT);
                else if (spent >= SOON_MS) {
                    next(Step.MENU);
                    mc.player.connection.sendCommand(FightLogic.MENTAL);
                }
            }
            case MENU -> {
                // Le menu du serveur s'ouvre comme d'habitude, puis le dernier choix est validé.
                if (mc.screen != null && mc.screen.getClass().getName().equals(TRAINING + "TelaTreinoImagem")) {
                    if (Settings.get().mentalFoes.isEmpty()) step = Step.NONE;
                    else start();
                } else if (spent > ANSWER_MS) step = Step.NONE;
            }
            // Refusé : le menu du serveur reste ouvert avec sa raison, on n'insiste pas.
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
            begin.invoke(null, List.copyOf(s.mentalFoes), s.mentalLevel);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            step = Step.NONE;
            ZenkaiSMPUtilities.LOGGER.warn("Mental training not restarted", e);
        } finally {
            ours = false;
        }
    }

    /** Encore en entraînement, cinématiques comprises : l'annonce attend la sortie. */
    static boolean inside() {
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
