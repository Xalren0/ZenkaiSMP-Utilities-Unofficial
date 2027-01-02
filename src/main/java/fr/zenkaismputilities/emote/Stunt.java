package fr.zenkaismputilities.emote;

/**
 * Picture of an attack of the server: its two animations, how long each lasts, and the ki that goes with them.
 *
 * @param cast      animation of the charge
 * @param fire      animation of the release, or null when the first one holds everything
 * @param castTicks when the attack leaves
 * @param entity    entity of DragonMineZ that draws the ki, or null
 * @param setup     its method that gives it its look, called with the player, no damage, then the values
 * @param blast     colours of the blast at the end, or null
 * @param blastAt   tick of this blast
 */
record Stunt(Shape shape, String cast, String fire, double castTicks, double fireTicks, String entity, String setup, Object[] values,
             int[] blast, double blastAt) {
    /** How the ki moves. */
    enum Shape { WAVE, LASER, BALL, DISC, BURST, DRAGON, PUNCH }

    double length() {
        return (castTicks + fireTicks) / 20;
    }
}
