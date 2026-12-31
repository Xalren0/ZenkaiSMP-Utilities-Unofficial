package fr.zenkaismputilities;

/** Montée et descente du vol stable, sans rien de Minecraft. */
final class FlightLogic {
    private FlightLogic() {}

    /** Le vol stable agit-il dans ce mode ? wanted : modes choisis ; held : la touche est tenue. */
    static boolean stable(boolean option, int wanted, int mode, boolean hold, boolean paused, boolean held) {
        return option && (wanted == StableFlight.BOTH || wanted == mode) && !(hold ? held : paused);
    }

    /** Même élan que le vol sur place de DragonMineZ : une seconde pour arriver à la vitesse maximale. */
    static final int MOST = 20;
    private static final double SCALE = 60;

    static int lift(int now, boolean up, boolean down) {
        if (up != down) return Math.max(-MOST, Math.min(MOST, now + (up ? 1 : -1)));
        return now - Integer.signum(now);
    }

    static double height(int lift) {
        return lift / SCALE;
    }
}
