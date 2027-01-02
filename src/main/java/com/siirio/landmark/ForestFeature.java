package com.siirio.landmark;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Draws this chunk's share of every tree rooted within REACH blocks of it. */
public final class ForestFeature extends Feature<NoneFeatureConfiguration> {
    private static final int CELL = 8, REACH = Templates.REACH;
    /** Chunks each way whose biome the cells within REACH may stand in. */
    private static final int AREAS = (REACH + 15 >> 4), SPAN = 2 * AREAS + 1;
    /** A great tree stands once in this many cells square, and nothing else within CLEAR blocks of it. */
    private static final int GREAT = 16, CLEAR = 30;

    public ForestFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomState random = level.getLevel().getChunkSource().randomState();
        if (TerrainFunction.of(random.router()) == null) return false;
        int minX = context.origin().getX() & ~15, minZ = context.origin().getZ() & ~15;
        long seed = level.getSeed();
        Canvas canvas = new Canvas(level, minX, minZ, seed);
        canvas.terrain = random;
        Isles.draw(canvas, level);
        Plants.draw(canvas, random);
        BambooRoads.draw(level, random, minX, minZ);
        // biomes around the chunk, looked up once per 16x16 area
        @SuppressWarnings("unchecked")
        ResourceKey<Biome>[] biomes = new ResourceKey[SPAN * SPAN];
        for (int cellX = Math.floorDiv(minX - REACH, CELL); cellX <= Math.floorDiv(minX + 15 + REACH, CELL); cellX++) {
            for (int cellZ = Math.floorDiv(minZ - REACH, CELL); cellZ <= Math.floorDiv(minZ + 15 + REACH, CELL); cellZ++) {
                candidate(level, context, random, canvas, biomes, cellX, cellZ, seed);
            }
        }
        return true;
    }

    private void candidate(WorldGenLevel level, FeaturePlaceContext<NoneFeatureConfiguration> context, RandomState random,
                           Canvas canvas, ResourceKey<Biome>[] biomes, int cellX, int cellZ, long seed) {
        Random r = new Random(Noise.mix(seed, cellX, cellZ, 11));
        double roll = r.nextDouble();
        // kept off the cell's edge, so two trunks never root side by side and read as one wall with several feet
        int x = cellX * CELL + 2 + r.nextInt(CELL - 3), z = cellZ * CELL + 2 + r.nextInt(CELL - 3);
        int areaX = (x >> 4) - (canvas.minX >> 4) + AREAS, areaZ = (z >> 4) - (canvas.minZ >> 4) + AREAS;
        ResourceKey<Biome> key = biomes[areaX + SPAN * areaZ];
        if (key == null) {
            // sampled far above the land, where depth never selects a cave biome
            var biome = context.chunkGenerator().getBiomeSource()
                    .getNoiseBiome((x >> 4) * 4 + 2, 78, (z >> 4) * 4 + 2, random.sampler());
            key = biomes[areaX + SPAN * areaZ] = biome.unwrapKey().orElse(Biomes.THE_VOID);
        }
        TerrainFunction function = TerrainFunction.of(random.router());
        long terrain = function.terrain().seed;
        // the same choice that paints the biome, so trees and colours change on one line
        Variants.Variant variant = Variants.pick(terrain, key, x, z, function);
        Forest forest = variant != null ? variant.forest() : Forest.BY_BIOME.get(key);
        if (forest == null) return;
        // some oak forests are autumn woods
        if (variant == null && key == Biomes.FOREST && Noise.noise(seed, x / 420.0, z / 420.0) > .68) forest = Forest.AUTUMN;
        if (forest.great() != null) {
            if (forest.great().equals("isles")) return;
            long h = Noise.mix(seed, Math.floorDiv(cellX, GREAT), Math.floorDiv(cellZ, GREAT), 61);
            int greatX = (Math.floorDiv(cellX, GREAT) * GREAT + 4 + (int) (h & 7)) * CELL + CELL / 2;
            int greatZ = (Math.floorDiv(cellZ, GREAT) * GREAT + 4 + (int) (h >>> 8 & 7)) * CELL + CELL / 2;
            // the frost tree brings a rock hill with it: only one great cell in four has one
            boolean stands = !forest.great().equals("frost_great") || (h >>> 16 & 3) == 0;
            if (stands && cellX == Math.floorDiv(greatX, CELL) && cellZ == Math.floorDiv(greatZ, CELL)) {
                great(canvas, context, random, r, forest, greatX, greatZ, terrain, function);
                return;
            }
            if (stands && Math.hypot(x - greatX, z - greatZ) < CLEAR) return;
        }
        // room to walk between trunks, most of all under the wide oak crowns
        double gap = forest.gap() * (forest.oaks() ? 1.6 : 1.25);
        double density = CELL * CELL / (gap * gap);
        if (roll > density || Landforms.inLandform(terrain, x, z, function)) {
            return;
        }
        Terrain.Column column = Columns.column(random, x, z);
        int ground = column.ground;
        boolean wet = key == Biomes.MANGROVE_SWAMP || key == Biomes.SWAMP;
        if (ground <= (wet ? 58 : context.chunkGenerator().getSeaLevel()) || ground > 250) return;
        int surface = column.blocks[ground - 1 - Terrain.Dim.OVERWORLD.minY];
        // the shore trees stand in beach sand
        boolean sand = surface == 7 && forest.species().length > 0 && forest.species()[0] == Groves.SWAY;
        if (surface != 1 && surface != 2 && surface != 15 && !sand) return;
        // ground on all four sides near the trunk
        if (Math.abs(Columns.ground(random, x + 3, z) - ground) > 3 || Math.abs(Columns.ground(random, x - 3, z) - ground) > 3
                || Math.abs(Columns.ground(random, x, z + 3) - ground) > 3
                || Math.abs(Columns.ground(random, x, z - 3) - ground) > 3) {
            return;
        }
        if (!standing(level, canvas, x, ground, z)) return;
        canvas.random = r;
        canvas.dye = forest.dye();
        canvas.look = canvas.dye == null ? -1 : Math.floorMod(key.location().getPath().hashCode(), 1000);
        if (canvas.dye == Leaf.CHERRY) canvas.petals(x, ground, z);
        double total = 0;
        for (int i = 1; i < forest.species().length; i += 2) total += (double) forest.species()[i];
        double pick = r.nextDouble() * total;
        for (int i = 0; i < forest.species().length; i += 2) {
            pick -= (double) forest.species()[i + 1];
            if (pick <= 0 || i + 2 >= forest.species().length) {
                Trees.Species species = (Trees.Species) forest.species()[i];
                species.grow(canvas, x, ground - 1, z);
                Beehives.hang(level, species, canvas.minX, canvas.minZ, x, ground - 1, z);
                return;
            }
        }
    }

    /**
     * The column's ground is what the noise made; carvers and stream channels cut it afterwards, so the real
     * blocks under the trunk are read too. Every chunk beside the root's own reads the same ones; farther chunks
     * cannot see them. The trunk keeps off its chunk's edge, so its neighbours are inside the same chunk.
     */
    private static boolean standing(WorldGenLevel level, Canvas canvas, int x, int ground, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        if (Math.abs((x >> 4) - (canvas.minX >> 4)) > 1 || Math.abs((z >> 4) - (canvas.minZ >> 4)) > 1) return true;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockState under = level.getBlockState(pos.set(x + dx, ground - 1, z + dz));
                if (under.isAir() || !under.getFluidState().isEmpty()) return false;
            }
        }
        return true;
    }

    private void great(Canvas canvas, FeaturePlaceContext<NoneFeatureConfiguration> context, RandomState random, Random r,
                       Forest forest, int x, int z, long terrain, TerrainFunction function) {
        if (Landforms.inLandform(terrain, x, z, function)) return;
        int ground = Columns.ground(random, x, z);
        if (ground <= context.chunkGenerator().getSeaLevel() || ground > 250 || !standing(context.level(), canvas, x, ground, z)) return;
        canvas.random = r;
        canvas.dye = null;
        canvas.look = -1;
        Trees.named(forest.great()).grow(canvas, x, ground - 1, z);
    }
}
