package fr.zenkaismputilities.render;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.wardrobe.Traits;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** DragonMineZ auras: rocks that rise from the ground, and the player's own aura seen in first person. */
public final class AuraView {
    private AuraView() {}

    /** Player whose aura dust or rocks DragonMineZ is creating, null otherwise: they are also used for ki impacts, which stay. */
    private static Player making;
    private static boolean rocks;

    /** DragonMineZ starts creating the rocks or the dust of this player. */
    public static void creating(Player player, boolean rock) {
        making = player;
        rocks = rock;
    }

    public static void created() {
        making = null;
        rocks = false;
    }

    public static Player making() {
        return making;
    }

    public static boolean makingRocks() {
        return rocks;
    }

    private static boolean searched;
    private static Method skills, active;
    /** Flight is read once per tick, not on each draw. */
    private static int readAt = -1;
    private static boolean flying;

    /** This player chose an aura without stones: nobody sees them (Traits). */
    public static boolean noRocks(Player player) {
        return Traits.any(player, Traits.NO_STONES);
    }

    public static boolean noDust(Player player) {
        return Traits.any(player, Traits.NO_DUST);
    }

    /** True when this aura is the player's own, seen through their eyes, and they do not want to see it. */
    public static boolean hidden(Player player) {
        Settings s = Settings.get();
        if (!s.effects.hideOwnAura && !s.effects.hideFlightAura) return false;
        Minecraft mc = Minecraft.getInstance();
        if (player != mc.player || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != player) return false;
        return s.effects.hideOwnAura || flying(player);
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
