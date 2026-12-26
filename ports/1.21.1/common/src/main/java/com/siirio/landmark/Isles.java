package com.siirio.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The bonsai islets: mossy rock rising 4, 6, 8 or 11 blocks out of the water, parted by channels 2 to 4 wide,
 * with a bonsai on most. Every column is a function of its place alone, so chunks always agree.
 */
final class Isles {
    private static final ResourceKey<Biome> BIOME =
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Landmark.ID, "bonsai_isles"));
    private static final int CELL = 19, REACH = 20, CHANNEL = Integer.MIN_VALUE;
    private static final Block[] PLANTS = {Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS,
            Blocks.SHORT_GRASS, Blocks.DANDELION, Blocks.AZURE_BLUET, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.OXEYE_DAISY};

    private Isles() {
    }

    static void draw(Canvas c, WorldGenLevel level) {
        int sea = level.getSeaLevel() - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = c.minX; x < c.minX + 16; x++) {
            for (int z = c.minZ; z < c.minZ + 16; z++) {
                if (!level.getBiome(pos.set(x, sea, z)).is(BIOME)) continue;
                column(c, x, z, sea, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
            }
        }
        for (int i = Math.floorDiv(c.minX - REACH, CELL); i <= Math.floorDiv(c.minX + 15 + REACH, CELL); i++) {
            for (int j = Math.floorDiv(c.minZ - REACH, CELL); j <= Math.floorDiv(c.minZ + 15 + REACH, CELL); j++) {
                if (Noise.hash(c.seed ^ 75, i, j) < .1) continue;
                int x = (int) Math.round(middle(c.seed, i, j, 79, i)), z = (int) Math.round(middle(c.seed, i, j, 80, j));
                if (c.misses(x, z, REACH) || !level.getBiome(pos.set(x, sea, z)).is(BIOME)) continue;
                int top = top(c.seed, x, z, sea);
                if (top == CHANNEL) continue;
                int pick = (int) (Noise.hash(c.seed ^ 76, i, j) * 997);
                Templates.place(c, "bonsai", pick % 45 / 5, x, top + 1, z, pick % 4, Noise.hash(c.seed ^ 77, i, j) < .5);
            }
        }
    }

    private static double middle(long seed, int i, int j, int salt, int along) {
        return (along + .2 + .6 * Noise.hash(seed ^ salt, i, j)) * CELL;
    }

    /** The top block of the islet at x,z, or CHANNEL in the water between two. */
    private static int top(long seed, int x, int z, int sea) {
        double wx = x + 6 * (Noise.noise(seed ^ 71, x / 9.0 + 30, z / 9.0 + 30) - .5);
        double wz = z + 6 * (Noise.noise(seed ^ 72, x / 9.0 + 30, z / 9.0 + 30) - .5);
        double first = 1e9, second = 1e9;
        int oi = 0, oj = 0;
        int cellX = (int) Math.floor(wx / CELL), cellZ = (int) Math.floor(wz / CELL);
        for (int i = cellX - 2; i <= cellX + 2; i++) {
            for (int j = cellZ - 2; j <= cellZ + 2; j++) {
                double d = Math.hypot(wx - middle(seed, i, j, 79, i), wz - middle(seed, i, j, 80, j));
                if (d < first) {
                    second = first;
                    first = d;
                    oi = i;
                    oj = j;
                } else if (d < second) second = d;
            }
        }
        if (second - first < gap(seed, x, z)) return CHANNEL;
        return sea + new int[]{4, 6, 8, 11}[(int) (Noise.hash(seed ^ 84, oi, oj) * 4)];
    }

    private static double gap(long seed, int x, int z) {
        return 2 + 2 * Math.max(0, Math.min(1, (Noise.noise(seed ^ 81, x / 13.0 + 30, z / 13.0 + 30) - .3) * 2.5));
    }

    private static void column(Canvas c, int x, int z, int sea, int floor) {
        int top = top(c.seed, x, z, sea);
        if (top == CHANNEL || floor > top) return;
        double n = Noise.hash(c.seed ^ 73, x, z);
        for (int y = floor; y < top; y++) {
            double r = Noise.noise(c.seed ^ 82, (x + z) / 2.5 + 40, y / 1.7 + 40), h = Noise.hash(c.seed ^ 83, x * 31 + y, z);
            c.log(x, y, z, (r > .66 ? Blocks.MOSSY_COBBLESTONE : h < .2 ? Blocks.ANDESITE
                    : y == top - 1 && h < .6 ? Blocks.MOSS_BLOCK : Blocks.STONE).defaultBlockState());
        }
        // the rim is where the channel lies within a couple of blocks
        boolean rim = false, inland = true;
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            if (top(c.seed, x + d[0], z + d[1], sea) != top) inland = false;
            if (top(c.seed, x + d[0] / 2, z + d[1] / 2, sea) != top) rim = true;
        }
        c.log(x, top, z, (rim && n < .3 ? Blocks.MOSSY_COBBLESTONE : n < .68 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK)
                .defaultBlockState());
        if (!inland || rim && n < .3) return;
        if (n < .05) c.leaf(x, top + 1, z, Materials.leaves(Blocks.AZALEA_LEAVES));
        else if (Noise.hash(c.seed ^ 74, x, z) < .12) {
            c.leaf(x, top + 1, z, PLANTS[(int) (Noise.hash(c.seed ^ 85, x, z) * PLANTS.length)].defaultBlockState());
        }
    }
}
