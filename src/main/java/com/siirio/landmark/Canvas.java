package com.siirio.landmark;

import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.core.Direction;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Draws tree shapes into one chunk only. A tree wider than a feature may write is drawn by every chunk
 * it touches, each clipping to itself; the random sequence never depends on the clip box.
 */
final class Canvas {
    private final WorldGenLevel level;
    final int minX, minZ;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    final long seed;
    Random random;
    /** Leaf family that replaces every species' own in this biome, or null. */
    Leaf dye;
    /** Which five shapes of a species this biome grows, or -1 for all of them. */
    int look = -1;
    /** The terrain, for species that look about them; set by the forest feature. */
    RandomState terrain;
    /** How far past the chunk drawing may reach; only for features that write into neighbours. */
    int margin;

    Canvas(WorldGenLevel level, int minX, int minZ, long seed) {
        this.level = level;
        this.minX = minX;
        this.minZ = minZ;
        this.seed = seed;
    }

    /** The leaves of the tree being drawn. */
    BlockState foliage(Leaf own) {
        return (dye == null ? own : dye).state();
    }

    /** A log lying along {@code axis}; other blocks unchanged. */
    static BlockState along(BlockState state, Direction.Axis axis) {
        return state.hasProperty(RotatedPillarBlock.AXIS) ? state.setValue(RotatedPillarBlock.AXIS, axis) : state;
    }

    double range(double a, double b) {
        return a + random.nextDouble() * (b - a);
    }

    /** Fallen cherry petals on the grass around a trunk at x,z whose ground is {@code ground}. */
    void petals(int x, int ground, int z) {
        int r = 5;
        if (misses(x, z, r)) return;
        for (int px = Math.max(minX, x - r); px <= Math.min(minX + 15, x + r); px++) {
            for (int pz = Math.max(minZ, z - r); pz <= Math.min(minZ + 15, z + r); pz++) {
                double near = 1 - Math.hypot(px - x, pz - z) / (r + 1);
                if (Noise.hash(seed ^ 0xBE7AL, px, pz) > near) continue;
                for (int y = ground + 3; y >= ground - 3; y--) {
                    if (!level.getBlockState(pos.set(px, y - 1, pz)).is(Blocks.GRASS_BLOCK)) continue;
                    if (!level.getBlockState(pos.set(px, y, pz)).isAir()) break;
                    long h = Noise.mix(seed, px, pz, 41);
                    level.setBlock(pos, Blocks.PINK_PETALS.defaultBlockState()
                            .setValue(PinkPetalsBlock.AMOUNT, 1 + (int) (h & 3))
                            .setValue(PinkPetalsBlock.FACING, Direction.from2DDataValue((int) (h >>> 2 & 3))), 2 | 16);
                    break;
                }
            }
        }
    }

    /** A tree whose foot would hang further than this over the ground is not grown at all. */
    static final int DEEPEST = 5;

    /** Where to note every block the tree is given, for a caller that hangs things on it; null otherwise. */
    java.util.List<BlockPos> placed;

    private boolean set(int x, int y, int z, BlockState state, boolean log) {
        if (x < minX - margin || x > minX + 15 + margin || z < minZ - margin || z > minZ + 15 + margin || level.isOutsideBuildHeight(y)) return false;
        BlockState old = level.getBlockState(pos.set(x, y, z));
        // a trunk also takes the place of the biome's flowers and shrubs, or it would have holes
        if (old.isAir() || old.canBeReplaced() || log && (old.is(BlockTags.LEAVES) || old.is(BlockTags.FLOWERS))) {
            level.setBlock(pos, state, 2 | 16);
            if (placed != null) placed.add(pos.immutable());
            return true;
        }
        return false;
    }

    boolean misses(int x, int z, double r) {
        r += margin;
        return x + r < minX || x - r > minX + 15 || z + r < minZ || z - r > minZ + 15;
    }

    void log(int x, int y, int z, BlockState state) {
        set(x, y, z, state, true);
    }

    /** Carries a foot log down to whatever will hold it, so no trunk or root hangs over a dip. */
    void foot(int x, int y, int z, BlockState state) {
        for (int below = y - 1; below >= y - DEEPEST && set(x, below, z, state, true); below--) {
        }
    }

    boolean leaf(int x, int y, int z, BlockState state) {
        return set(x, y, z, state, false);
    }

    /** One block of a cave vine strand; the head is as old as it gets, so the strand keeps its length. */
    boolean vineStrand(int x, int y, int z, boolean head, boolean berries) {
        BlockState state = head ? Blocks.CAVE_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, 25)
                : Blocks.CAVE_VINES_PLANT.defaultBlockState();
        return set(x, y, z, state.setValue(CaveVines.BERRIES, berries), false);
    }

    /** Lays something on the grass block of this column found near {@code ground}. */
    void onGrass(int x, int ground, int z, BlockState state) {
        for (int y = ground + 3; y >= ground - 3; y--) {
            if (!level.getBlockState(pos.set(x, y - 1, z)).is(Blocks.GRASS_BLOCK)) continue;
            if (level.getBlockState(pos.set(x, y, z)).isAir()) level.setBlock(pos, state, 2 | 16);
            return;
        }
    }

    /** A vine on the {@code face} side of its block, clinging to whatever stands there; false where it cannot go. */
    boolean vine(int x, int y, int z, Direction face) {
        return set(x, y, z, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(face), true), false);
    }

    /** A flat round slice of wood about x,z: radius 0 is one block, 1 a plus, 1.5 a square of three. */
    void slice(int x, int y, int z, double radius, BlockState state) {
        int reach = (int) radius;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz <= radius * radius + .25) log(x + dx, y, z + dz, state);
            }
        }
    }

    /** An upright trunk from y to y + height, thinning from one radius to the other. */
    void trunk(int x, int y, int z, int height, double bottom, double top, BlockState state) {
        for (int i = 0; i <= height; i++) slice(x, y + i, z, bottom + (top - bottom) * i / Math.max(1, height), state);
    }

    /**
     * One line of blocks from (ax,ay,az) to (bx,by,bz), relative to x,y,z. Each block shares a face with the one
     * before, so a slanting bough never breaks into dots.
     */
    void line(int x, int y, int z, int ax, int ay, int az, int bx, int by, int bz, BlockState state) {
        int nx = Math.abs(bx - ax), ny = Math.abs(by - ay), nz = Math.abs(bz - az);
        int i = 0, j = 0, k = 0;
        Direction.Axis axis = Direction.Axis.Y;
        while (true) {
            log(x + ax + Integer.signum(bx - ax) * i, y + ay + Integer.signum(by - ay) * j,
                    z + az + Integer.signum(bz - az) * k, along(state, axis));
            if (i == nx && j == ny && k == nz) return;
            // step the axis that lags most behind the straight line
            double tx = i < nx ? (i + .5) / nx : 2, ty = j < ny ? (j + .5) / ny : 2, tz = k < nz ? (k + .5) / nz : 2;
            if (ty <= tx && ty <= tz) {
                j++;
                axis = Direction.Axis.Y;
            } else if (tx <= tz) {
                i++;
                axis = Direction.Axis.X;
            } else {
                k++;
                axis = Direction.Axis.Z;
            }
        }
    }

    /**
     * A smooth egg of leaves from y upwards, the same on all four sides; {@code widest} is the share of its
     * height at which it is broadest.
     */
    void crown(int x, int y, int z, int height, double radius, double widest, BlockState state) {
        if (misses(x, z, radius + 1)) return;
        int reach = (int) Math.ceil(radius);
        for (int i = 0; i < height; i++) {
            double u = (i + .5) / height;
            double off = (u - widest) / (u < widest ? widest + .15 : 1.04 - widest);
            double r = radius * Math.sqrt(Math.max(0, 1 - off * off));
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dz * dz <= r * r + r * .5) set(x + dx, y + i, z + dz, state, false);
                }
            }
        }
    }

    /**
     * A crooked bough from the trunk at x,z, from height {@code from} out along {@code angle} to height {@code to};
     * returns its tip {x, y, z}.
     */
    int[] bough(int x, int y, int z, double angle, double reach, int from, int to, BlockState state) {
        int ex = (int) Math.round(Math.cos(angle) * reach), ez = (int) Math.round(Math.sin(angle) * reach);
        double t = range(.35, .65), side = range(-1.6, 1.6);
        int lift = random.nextInt(3) - 1;
        int mx = (int) Math.round(Math.cos(angle) * reach * t - Math.sin(angle) * side);
        int mz = (int) Math.round(Math.sin(angle) * reach * t + Math.cos(angle) * side);
        int my = (int) Math.round(from + (to - from) * t) + (reach > 2.5 ? lift : 0);
        line(x, y, z, 0, from, 0, mx, my, mz, state);
        line(x, y, z, mx, my, mz, ex, to, ez, state);
        return new int[]{x + ex, y + to, z + ez};
    }

    /**
     * A trunk that wanders up to {@code drift} blocks and carries knots; returns the {x, z} shift at each height.
     */
    int[][] stem(int x, int y, int z, int height, double bottom, double top, int drift, BlockState state) {
        int[][] at = new int[height + 1][2];
        int ox = 0, oz = 0, next = 2 + random.nextInt(4);
        for (int i = 0; i <= height; i++) {
            double r = bottom + (top - bottom) * i / Math.max(1, height);
            if (i == next || i == height * 3 / 4 && (ox != 0 || oz != 0)) {
                next += 3 + random.nextInt(4);
                int dir = random.nextInt(4), nx = ox, nz = oz;
                if (ox != 0 || oz != 0 || i > height * 3 / 5) nx = nz = 0;
                else if (dir < 2) nx = Math.min(drift, 1) * (1 - 2 * dir);
                else nz = Math.min(drift, 1) * (5 - 2 * dir);
                if (nx != ox || nz != oz) slice(x + ox, y + i, z + oz, r, state);
                ox = nx;
                oz = nz;
            }
            slice(x + ox, y + i, z + oz, r, state);
            boolean knot = random.nextDouble() < .11;
            int dir = random.nextInt(4), out = (int) r + 1;
            if (knot && i > 0 && i < height - 1) {
                log(x + ox + (dir == 0 ? out : dir == 1 ? -out : 0), y + i, z + oz + (dir == 2 ? out : dir == 3 ? -out : 0),
                        along(state, dir < 2 ? Direction.Axis.X : Direction.Axis.Z));
            }
            at[i][0] = ox;
            at[i][1] = oz;
        }
        return at;
    }
}
