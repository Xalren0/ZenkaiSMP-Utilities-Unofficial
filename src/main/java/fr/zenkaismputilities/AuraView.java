package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/** Auras de DragonMineZ : pierres qui s'envolent du sol, et sa propre aura vue en première personne. */
public final class AuraView {
    private AuraView() {}

    /** Joueur dont DragonMineZ crée la poussière ou les pierres d'aura, sinon null : elles servent aussi aux impacts de ki, qui restent. */
    public static Player making;
    public static boolean makingRocks;

    private static boolean searched;
    private static Method skills, active;
    /** Le vol est relu une fois par tick, pas à chaque dessin. */
    private static int readAt = -1;
    private static boolean flying;

    public static boolean noRocks() {
        return Settings.get().hideAuraRocks;
    }

    public static boolean noDust() {
        return Settings.get().hideAuraDust;
    }

    /** Vrai si cette aura est celle du joueur, vue par ses yeux, et qu'il ne veut pas la voir. */
    public static boolean hidden(Player player) {
        Settings s = Settings.get();
        if (!s.hideOwnAura && !s.hideFlightAura) return false;
        Minecraft mc = Minecraft.getInstance();
        if (player != mc.player || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != player) return false;
        return s.hideOwnAura || flying(player);
    }

    private static void search() {
        searched = true;
        try {
            Class<?> stats = Class.forName("com.dragonminez.common.stats.StatsData");
            skills = stats.getMethod("getSkills");
            active = skills.getReturnType().getMethod("isSkillActive", String.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.info("DragonMineZ flight not found", e);
        }
    }

    private static boolean flying(Player player) {
        if (readAt == player.tickCount) return flying;
        readAt = player.tickCount;
        flying = player.getAbilities().flying || player.isFallFlying();
        if (flying) return true;
        if (!searched) search();
        if (active == null) return false;
        try {
            Object data = Reflect.stats(player);
            flying = data != null && (boolean) active.invoke(skills.invoke(data), "fly");
        } catch (ReflectiveOperationException | RuntimeException e) {
            active = null;
        }
        return flying;
    }
}
