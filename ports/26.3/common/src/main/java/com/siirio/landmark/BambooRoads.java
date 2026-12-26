package com.siirio.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BambooLeaves;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The bamboo roads country: a dense grove crossed by winding dirt lanes with broken mud brick edging. A lane is a
 * contour line of warped noise, so it flows, forks at a slant and never ends at a chunk or biome corner.
 */
final class BambooRoads {
    private static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Landmark.ID, "bamboo_roads"));

    private BambooRoads() {
    }

    static void draw(WorldGenLevel level, RandomState random, int minX, int minZ) {
        long seed = level.getSeed();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                // the biome first: the height below costs far more, and most chunks have no bamboo roads
                int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                if (!level.getBiome(pos.set(x, top, z)).is(BIOME)) continue;
                int ground = Columns.ground(random, x, z);
                BlockState soil = level.getBlockState(pos.set(x, ground - 1, z));
                if (!soil.is(BlockTags.DIRT)) continue;
                double wx = x + (Noise.noise(seed + 101, x / 31.0, z / 31.0) - .5) * 18;
                double wz = z + (Noise.noise(seed + 102, x / 31.0, z / 31.0) - .5) * 18;
                // blocks beyond the nearer lane's edge: negative on a lane
                double edge = Math.min(lane(seed + 103, wx, wz, 96, 2.8), lane(seed + 104, wx, wz, 63, 1.4));
                double roll = Noise.hash(seed + 105, x, z);
                if (edge <= 0) {
                    clear(level, pos, x, ground, z);
                    level.setBlock(pos.set(x, ground - 1, z), (roll < .45 ? Blocks.COARSE_DIRT : roll < .75
                            ? Blocks.ROOTED_DIRT : Blocks.DIRT).defaultBlockState(), 2 | 16);
                } else if (edge <= 1 && Noise.noise(seed + 106, x / 6.0, z / 6.0) > .62) {
                    clear(level, pos, x, ground, z);
                    int height = Noise.noise(seed + 107, x / 4.0, z / 4.0) > .66 ? 2 : 1;
                    for (int i = 0; i < height; i++) {
                        level.setBlock(pos.set(x, ground + i, z), Blocks.MUD_BRICKS.defaultBlockState(), 2 | 16);
                    }
                } else {
                    if (Noise.noise(seed + 108, x / 11.0, z / 11.0) > .42) {
                        level.setBlock(pos.set(x, ground - 1, z), Blocks.PODZOL.defaultBlockState(), 2 | 16);
                    }
                    if (edge > 1 && roll < .17) stalk(level, pos, x, ground, z, 9 + (int) (Noise.hash(seed + 109, x, z) * 9));
                }
            }
        }
    }

    /** Blocks from x,z to the .5 contour of a noise of this scale, less the lane's half width. */
    private static double lane(long seed, double x, double z, double scale, double half) {
        double here = Noise.noise(seed, x / scale, z / scale) - .5;
        double gx = Noise.noise(seed, (x + 1) / scale, z / scale) - .5 - here;
        double gz = Noise.noise(seed, x / scale, (z + 1) / scale) - .5 - here;
        // the floor on the slope keeps a flat patch of noise from becoming a wide bare square
        return Math.abs(here) / Math.max(Math.hypot(gx, gz), .5 / scale) - half;
    }

    /** Takes the biome's grass and flowers off a column that is paved. */
    private static void clear(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int ground, int z) {
        for (int y = ground; y < ground + 2; y++) {
            BlockState there = level.getBlockState(pos.set(x, y, z));
            if (there.canBeReplaced() || there.is(BlockTags.FLOWERS)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }

    private static void stalk(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int ground, int z, int height) {
        // full grown, so it never grows on by itself
        BlockState stem = Blocks.BAMBOO.defaultBlockState().setValue(BambooStalkBlock.AGE, 1)
                .setValue(BambooStalkBlock.STAGE, 1);
        for (int i = 0; i < height; i++) {
            BlockState there = level.getBlockState(pos.set(x, ground + i, z));
            if (!there.isAir() && !there.canBeReplaced()) return;
            BambooLeaves leaves = i >= height - 2 ? BambooLeaves.LARGE : i >= height - 4 ? BambooLeaves.SMALL : BambooLeaves.NONE;
            level.setBlock(pos, stem.setValue(BambooStalkBlock.LEAVES, leaves), 2 | 16);
        }
    }
}
