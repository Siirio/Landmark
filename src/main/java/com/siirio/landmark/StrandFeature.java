package com.siirio.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Pale climbable strands that wind up each pillar to between 30 and 80 percent of its height. */
public final class StrandFeature extends Feature<NoneFeatureConfiguration> {
    private static final double[] TOPS = {.8, .3, .6, .4, .5};

    public StrandFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        var random = level.getLevel().getChunkSource().randomState();
        int index = 0;
        for (SpikeFeature.EndSpike spike : SpikeFeature.getSpikesForLevel(level)) {
            index++;
            int x = spike.getCenterX(), z = spike.getCenterZ();
            if (x >> 4 != origin.getX() >> 4 || z >> 4 != origin.getZ() >> 4) continue;
            int ground = Columns.ground(random, x, z);
            int height = spike.getHeight() - ground;
            for (int k = 0; k < TOPS.length; k++) {
                double start = k * 1.2566 + index;
                double turn = (k % 2 == 0 ? 1 : -1) * (1.4 + Noise.hash(level.getSeed(), index, k) * 2.2);
                for (int y = 0; y < height * TOPS[k]; y++) {
                    double angle = start + turn * y / height;
                    attach(level, x, z, spike.getRadius(), ground + y, angle);
                    attach(level, x, z, spike.getRadius(), ground + y, angle + .18);
                    // short side tendrils reach around the pillar
                    if (y % 19 == 11) {
                        for (int t = 1; t < 9; t++) {
                            attach(level, x, z, spike.getRadius(), ground + y + t / 3, angle + t * .16 * (k % 2 == 0 ? -1 : 1));
                        }
                    }
                }
            }
        }
        return true;
    }

    private static boolean inPillar(int dx, int dz, int radius) {
        return dx * dx + dz * dz <= radius * radius + 1;
    }

    private static void attach(WorldGenLevel level, int centreX, int centreZ, int radius, int y, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double r = radius;
        int dx, dz;
        do {
            dx = (int) Math.round(cos * r);
            dz = (int) Math.round(sin * r);
            r += .5;
        } while (inPillar(dx, dz, radius));
        Direction toward = Math.abs(cos) > Math.abs(sin) ? (dx > 0 ? Direction.WEST : Direction.EAST)
                : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
        if (!inPillar(dx + toward.getStepX(), dz + toward.getStepZ(), radius)) return;
        BlockPos pos = new BlockPos(centreX + dx, y, centreZ + dz);
        BlockState old = level.getBlockState(pos);
        if (!old.isAir() && !old.is(Landmark.PALE_STRAND.get())) return;
        BlockState state = old.isAir() ? Landmark.PALE_STRAND.get().defaultBlockState() : old;
        level.setBlock(pos, state.setValue(VineBlock.getPropertyForFace(toward), true), 2 | 16);
    }
}
