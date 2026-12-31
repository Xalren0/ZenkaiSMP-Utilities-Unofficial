package fr.zenkaismputilities.render.fast;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.LazyOptional;

/**
 * DragonMineZ creates a complete fallback character, hairstyles included, for each bone of each player, although the real one is almost
 * always there. Here, it is only created when it is used.
 */
public final class SpareStats {
    private static MethodHandle make;

    private SpareStats() {}

    /** Replaces {@code optional.orElse(new StatsData(player))}, see CompatPlugin. */
    @SuppressWarnings("unchecked")
    public static Object or(LazyOptional<?> optional, Player player) {
        Object real = ((LazyOptional<Object>) optional).orElse(null);
        return real != null ? real : spare(player);
    }

    private static Object spare(Player player) {
        try {
            if (make == null) {
                Class<?> stats = Class.forName("com.dragonminez.common.stats.StatsData");
                make = MethodHandles.publicLookup().findConstructor(stats, MethodType.methodType(void.class, Player.class))
                        .asType(MethodType.methodType(Object.class, Player.class));
            }
            return (Object) make.invokeExact(player);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
