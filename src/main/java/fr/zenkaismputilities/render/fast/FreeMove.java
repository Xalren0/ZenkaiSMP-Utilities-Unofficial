package fr.zenkaismputilities.render.fast;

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
 * Aura particles (dust, pebbles) look for collisions twenty times per second, almost always in empty space or on full blocks. What they
 * may hit is looked up here, in the same blocks, in the same order and with the same rules as the game; the collision itself is still
 * computed by the game. The grains of an aura all read the same blocks: the answer of each block is kept for one particle tick.
 */
public final class FreeMove {
    private static final int FULL = 1, OTHER = 2, LARGE = 4, PISTON = 8, SIZE = 1 << 14;
    private static final long NONE = Long.MIN_VALUE;
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
    private static final long[] PLACES = new long[SIZE];
    private static final byte[] KINDS = new byte[SIZE];
    /** Full cube already in place, per block: it only depends on the place. */
    private static final long[] CUBE_PLACES = new long[SIZE];
    private static final VoxelShape[] CUBES = new VoxelShape[SIZE];
    private static final List<VoxelShape> FOUND = new ArrayList<>();
    private static Level known;
    private static boolean ticking;

    private FreeMove() {}

    /** Start and end of the particle tick: between the two, no block changes. */
    public static void tick(boolean on) {
        ticking = on;
        if (on) Arrays.fill(PLACES, NONE);
        known = null;
    }

    /** What the game would find on this path, or null when it must be left to search. Game thread only, reused list. */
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
                    // How many edges: corners never count, edges and faces almost never.
                    int edge = side + (x == ax || x == bx ? 1 : 0);
                    if (edge == 3) continue;
                    int kind = keep ? kept(level, x, y, z) : kind(level, x, y, z);
                    if (kind == 0 || edge == 1 && (kind & LARGE) == 0 || edge == 2 && (kind & PISTON) == 0) continue;
                    // A shape other than a cube is left to the game.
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

    /** 0: nothing to hit here. */
    private static int kind(Level level, int x, int y, int z) {
        BlockGetter chunk = level.getChunkForCollisions(x >> 4, z >> 4);
        if (chunk == null) return 0;
        BlockState state = chunk.getBlockState(AT.set(x, y, z));
        if (state.isAir()) return 0;
        VoxelShape shape = state.getCollisionShape(level, AT);
        if (shape.isEmpty()) return 0;
        return (shape == Shapes.block() ? FULL : OTHER) | (state.hasLargeCollisionShape() ? LARGE : 0) | (state.is(Blocks.MOVING_PISTON)
                ? PISTON : 0);
    }
}
