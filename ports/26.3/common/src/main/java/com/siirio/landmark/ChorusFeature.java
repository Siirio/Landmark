package com.siirio.landmark;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** The preview's chorus trees on the End landmarks, as real chorus plants. */
final class ChorusFeature extends Feature<NoneFeatureConfiguration> {
    /** How many trees the preview scatters over each scene's square. */
    private static final Map<String, Integer> TREES = Map.of("hanging_root_isles", 90,
            "void_arches", 80, "monolith_garden", 60,
            "broken_plates", 90, "end_canyon", 80, "ruined_end_city", 100, "arena", 70);
    /** Chunks in the scene's 448-block square. */
    private static final double CHUNKS = 784;

    ChorusFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        TerrainFunction function = TerrainFunction.of(level.getLevel().getChunkSource().randomState().router());
        if (function == null || function.dim != Terrain.Dim.END) return false;
        BlockPos origin = context.origin();
        Terrain.Site site = Realms.end(function.terrain().seed, Realms.endCell(origin.getX() + 8),
                Realms.endCell(origin.getZ() + 8));
        if (site == null) return false;
        Integer trees = TREES.get(LandmarkBiomes.landmarkName(site.id()));
        if (trees == null) return false;
        RandomSource random = context.random();
        double share = trees / CHUNKS;
        int tries = (int) share + (random.nextDouble() < share % 1 ? 1 : 0);
        boolean placed = false;
        for (int i = 0; i < tries; i++) {
            int x = origin.getX() + random.nextInt(16), z = origin.getZ() + random.nextInt(16);
            if (Math.max(Math.abs(x - site.centreX()), Math.abs(z - site.centreZ())) >= Scene.N) continue;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            if (level.isEmptyBlock(at) && level.getBlockState(at.below()).is(Blocks.END_STONE)) {
                ChorusFlowerBlock.generatePlant(level, at, random, 8);
                placed = true;
            }
        }
        return placed;
    }
}
