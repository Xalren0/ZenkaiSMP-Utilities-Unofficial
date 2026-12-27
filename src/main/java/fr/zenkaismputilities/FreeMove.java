package fr.zenkaismputilities;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Les particules des auras (poussière, cailloux) cherchent des collisions vingt fois par seconde, presque toujours dans
 * le vide ou sur des blocs pleins. On cherche ici, dans les mêmes blocs, le même ordre et avec les mêmes règles que le jeu, ce
 * qu'elles peuvent heurter ; le calcul du choc reste celui du jeu. Les grains d'une aura relisent tous les mêmes blocs : la
 * réponse de chaque bloc est gardée le temps d'un tick des particules.
 */
public final class FreeMove {
    private static final int FULL = 1, OTHER = 2, LARGE = 4, PISTON = 8, SIZE = 1 << 14;
    private static final long NONE = Long.MIN_VALUE;
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
    private static final long[] PLACES = new long[SIZE];
    private static final byte[] KINDS = new byte[SIZE];
    /** Cube plein déjà placé, par bloc : il ne dépend que de la place. */
    private static final long[] CUBE_PLACES = new long[SIZE];
    private static final VoxelShape[] CUBES = new VoxelShape[SIZE];
    private static final List<VoxelShape> FOUND = new ArrayList<>();
    private static Level known;
    private static boolean ticking;

    private FreeMove() {}

    /** Début et fin du tick des particules : entre les deux, aucun bloc ne change. */
    public static void tick(boolean on) {
        ticking = on;
        if (on) Arrays.fill(PLACES, NONE);
        known = null;
    }

    /** Ce que le jeu trouverait sur ce trajet, ou null s'il faut le laisser chercher. Fil du jeu seulement, liste réutilisée. */
    public static List<VoxelShape> around(Level level, AABB box, Vec3 move) {
        double x0 = box.minX, y0 = box.minY, z0 = box.minZ, x1 = box.maxX, y1 = box.maxY, z1 = box.maxZ;
        if (move.x < 0) x0 += move.x;
        else x1 += move.x;
        if (move.y < 0) y0 += move.y;
        else y1 += move.y;
        if (move.z < 0) z0 += move.z;
        else z1 += move.z;
        int ax = Mth.floor(x0 - 1.0E-7) - 1, ay = Mth.floor(y0 - 1.0E-7) - 1, az = Mth.floor(z0 - 1.0E-7) - 1;
        int bx = Mth.floor(x1 + 1.0E-7) + 1, by = Mth.floor(y1 + 1.0E-7) + 1, bz = Mth.floor(z1 + 1.0E-7) + 1;
        if (known == null) known = level;
        boolean keep = ticking && known == level;
        FOUND.clear();
        for (int z = az; z <= bz; z++) {
            for (int y = ay; y <= by; y++) {
                int side = (z == az || z == bz ? 1 : 0) + (y == ay || y == by ? 1 : 0);
                for (int x = ax; x <= bx; x++) {
                    // Combien de bords : les coins ne comptent jamais, les arêtes et les faces presque jamais.
                    int edge = side + (x == ax || x == bx ? 1 : 0);
                    if (edge == 3) continue;
                    int kind = keep ? kept(level, x, y, z) : kind(level, x, y, z);
                    if (kind == 0 || edge == 1 && (kind & LARGE) == 0 || edge == 2 && (kind & PISTON) == 0) continue;
                    // Une forme autre qu'un cube est laissée au jeu.
                    if ((kind & FULL) == 0) return null;
                    if (x0 < x + 1.0 && x1 > x && y0 < y + 1.0 && y1 > y && z0 < z + 1.0 && z1 > z) FOUND.add(cube(x, y, z));
                }
            }
        }
        return FOUND;
    }

    private static VoxelShape cube(int x, int y, int z) {
        long place = BlockPos.asLong(x, y, z);
        int slot = slot(x, y, z);
        VoxelShape cube = CUBES[slot];
        if (cube == null || CUBE_PLACES[slot] != place) {
            CUBES[slot] = cube = Shapes.block().move(x, y, z);
            CUBE_PLACES[slot] = place;
        }
        return cube;
    }

    private static int slot(int x, int y, int z) {
        return (x & 31) << 9 | (z & 31) << 4 | y & 15;
    }

    private static int kept(Level level, int x, int y, int z) {
        long place = BlockPos.asLong(x, y, z);
        int slot = slot(x, y, z);
        if (PLACES[slot] == place) return KINDS[slot];
        int kind = kind(level, x, y, z);
        PLACES[slot] = place;
        KINDS[slot] = (byte) kind;
        return kind;
    }

    /** 0 : rien à heurter ici. */
    private static int kind(Level level, int x, int y, int z) {
        BlockGetter chunk = level.getChunkForCollisions(x >> 4, z >> 4);
        if (chunk == null) return 0;
        BlockState state = chunk.getBlockState(AT.set(x, y, z));
        if (state.isAir()) return 0;
        VoxelShape shape = state.getCollisionShape(level, AT);
        if (shape.isEmpty()) return 0;
        return (shape == Shapes.block() ? FULL : OTHER) | (state.hasLargeCollisionShape() ? LARGE : 0) | (state.is(Blocks.MOVING_PISTON) ? PISTON : 0);
    }
}
