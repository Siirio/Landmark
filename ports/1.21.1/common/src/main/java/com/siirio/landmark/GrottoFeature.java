package com.siirio.landmark;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The crystal mushroom cave: a dry winding bed between calcite and diorite terraces, crystals on floor and roof,
 * and mushrooms with amethyst caps.
 */
public final class GrottoFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<Biome> BIOME =
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Landmark.ID, "crystal_grotto"));
    /** How far past its chunk a mushroom may reach; features may write one chunk around. */
    private static final int MARGIN = 12;
    private static final int HIGHEST = 50;

    public GrottoFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int minX = context.origin().getX() & ~15, minZ = context.origin().getZ() & ~15;
        long seed = level.getSeed();
        Canvas c = new Canvas(level, minX, minZ, seed);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) dress(level, c, pos, x, z);
        }
        Canvas wide = new Canvas(level, minX, minZ, seed);
        wide.margin = MARGIN;
        mushrooms(level, wide, pos, new Random(Noise.mix(seed, minX, minZ, 63)));
        return true;
    }

    private static boolean ground(BlockState state) {
        return state.is(BlockTags.LUSH_GROUND_REPLACEABLE);
    }

    /** Terraces on every cave floor of the column, crystals and crystal veins on every roof. */
    private static void dress(WorldGenLevel level, Canvas c, BlockPos.MutableBlockPos pos, int x, int z) {
        double band = Math.abs(Noise.noise(c.seed ^ 91, x / 22.0, z / 22.0) - .5)
                + (Noise.noise(c.seed ^ 92, x / 6.0, z / 6.0) - .5) * .04;
        int high = band < .05 ? 0 : band < .09 ? 1 : 2;
        Block top = band < .05 ? Blocks.ROOTED_DIRT : band < .09 ? Blocks.CALCITE : band < .14 ? Blocks.DIORITE : Blocks.ROOTED_DIRT;
        if (band >= .14 && Noise.noise(c.seed ^ 93, x / 4.0, z / 4.0) > .7) {
            top = Blocks.CALCITE;
            high = 3;
        }
        double r = Noise.hash(c.seed ^ 94, x, z);
        BlockState below = level.getBlockState(pos.set(x, level.getMinBuildHeight() + 5, z));
        for (int y = level.getMinBuildHeight() + 6; y <= HIGHEST; y++) {
            BlockState here = level.getBlockState(pos.set(x, y, z));
            boolean floor = here.isAir() && ground(below), roof = below.isAir() && ground(here);
            below = here;
            if (floor && level.getBiome(pos).is(BIOME)) {
                int at = y - 1;
                if (high == 0) level.setBlock(pos.set(x, at, z), top.defaultBlockState(), 2 | 16);
                else {
                    level.setBlock(pos.set(x, at, z), Blocks.CALCITE.defaultBlockState(), 2 | 16);
                    for (int i = 1; i <= high; i++) c.log(x, at + i, z, (i == high ? top : Blocks.CALCITE).defaultBlockState());
                    at += high;
                }
                if (top == Blocks.CALCITE && r < .11) c.leaf(x, at + 1, z, cluster(Direction.UP));
                else if (top == Blocks.ROOTED_DIRT && r < .08) {
                    c.leaf(x, at + 1, z, (r < .04 ? Blocks.PINK_TULIP : Blocks.AZURE_BLUET).defaultBlockState());
                }
                // go on above what was just built
                y = Math.max(y, at + 1);
                below = level.getBlockState(pos.set(x, y, z));
            } else if (roof && level.getBiome(pos).is(BIOME)) {
                double vein = Noise.noise(c.seed ^ 97, (x + z) / 3.0 + 40, y / 2.6 + 40);
                if (vein > .6) {
                    level.setBlock(pos.set(x, y, z), (vein > .72 ? Blocks.AMETHYST_BLOCK : Blocks.CALCITE).defaultBlockState(), 2 | 16);
                    below = level.getBlockState(pos);
                }
                if (Noise.hash(c.seed ^ 98, x * 31 + y, z) < .03) c.leaf(x, y - 1, z, cluster(Direction.DOWN));
            }
        }
    }

    private static BlockState cluster(Direction facing) {
        return Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, facing);
    }

    private static void mushrooms(WorldGenLevel level, Canvas c, BlockPos.MutableBlockPos pos, Random random) {
        for (int attempt = 0; attempt < 5; attempt++) {
            int x = c.minX + random.nextInt(16), z = c.minZ + random.nextInt(16);
            int from = -50 + random.nextInt(HIGHEST + 50), shape = random.nextInt(4);
            double size = .55 + random.nextDouble() * .6;
            for (int y = from; y > level.getMinBuildHeight() + 6; y--) {
                if (!ground(level.getBlockState(pos.set(x, y - 1, z))) || !level.getBlockState(pos.set(x, y, z)).isAir()) continue;
                if (!level.getBiome(pos).is(BIOME)) break;
                int head = 1;
                while (head < 30 && level.getBlockState(pos.set(x, y + head, z)).isAir()) head++;
                double k = Math.min(size, (head - 2) / new double[]{17.5, 24, 15, 19}[shape]);
                if (k >= .4) shroom(c, x, y, z, k, shape);
                break;
            }
        }
    }

    /** A cap of amethyst blocks: a thick disc that rounds to a top, its underside hollow. */
    private static void cap(Canvas c, int x, int y, int z, double r, double tall, long seed) {
        int k = (int) Math.ceil(r);
        BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
        for (int dx = -k; dx <= k; dx++) {
            for (int dz = -k; dz <= k; dz++) {
                double d = Math.hypot(dx, dz) / (r + .35);
                if (d >= 1) continue;
                int top = y + (int) Math.round(tall * Math.sqrt(1 - d * d));
                int bottom = d > .6 ? y - 1 : y + (int) Math.round(tall * .3);
                for (int py = Math.min(bottom, top); py <= top; py++) c.log(x + dx, py, z + dz, amethyst);
                double h = Noise.hash(seed, dx, dz);
                if (h < .16) c.leaf(x + dx, top + 1, z + dz, cluster(Direction.UP));
                else if (d > .25 && h > .82) c.leaf(x + dx, Math.min(bottom, top) - 1, z + dz, cluster(Direction.DOWN));
            }
        }
    }

    /** Four shapes: wide parasol, tall bell, a family of three, two tiers. */
    private static void shroom(Canvas c, int x, int y, int z, double k, int shape) {
        BlockState w = Blocks.MUSHROOM_STEM.defaultBlockState();
        long seed = 200L + x * 31L + z;
        if (shape == 2) {
            int[][] at = {{0, 0, 12}, {5, 2, 8}, {-3, 5, 6}};
            for (int[] a : at) {
                int h = (int) Math.round(a[2] * k);
                Groves.limb(c, x, y, z, 0, 1, .6, w, new double[][]{{0, 0, 0}, {a[0] * .3, h * .5, a[1] * .3}, {a[0], h, a[1]}});
                cap(c, x + a[0], y + h, z + a[1], Math.max(2, a[2] * .36 * k), Math.max(2, a[2] * .24 * k), seed + a[2]);
            }
            return;
        }
        int h = (int) Math.round((shape == 1 ? 17 : 14) * k);
        double bend = 3.5 * k * (shape % 2 == 0 ? 1 : -1);
        Groves.limb(c, x, y, z, 0, 2.2 * k, k, w,
                new double[][]{{0, 0, 0}, {bend, h * .35, 0}, {-bend * .6, h * .7, bend * .4}, {0, h, 0}});
        if (shape == 1) cap(c, x, y + h - (int) (2 * k), z, 4.2 * k, 9 * k, seed);
        else if (shape == 3) {
            cap(c, x, y + h - (int) (6 * k), z, 6 * k, 2 * k, seed);
            Groves.limb(c, x, y, z, 0, k, .6, w, new double[][]{{0, h, 0}, {0, h + 3 * k, 0}});
            cap(c, x, y + h + (int) (2 * k), z, 3.8 * k, 3 * k, seed + 1);
        } else cap(c, x, y + h, z, 7.5 * k, 3.5 * k, seed);
    }
}
