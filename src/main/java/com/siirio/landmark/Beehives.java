package com.siirio.landmark;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;

/** A wild bee nest under the leaves beside the trunk of some of our broadleaf trees. */
final class Beehives {
    private static final Set<Trees.Species> HOSTS = Set.of(Trees.OAK, Trees.GRAND_OAK, Trees.SPLIT_OAK,
            Trees.AUTUMN_BIRCH, Trees.TALL_BIRCH, Trees.YOUNG_BIRCH, Trees.ASPEN, Trees.MAPLE, Trees.CHERRY,
            Trees.GOLDEN_TREE);
    private static final int ONE_IN = 24;

    private Beehives() {
    }

    /** Call after the tree at x,z is drawn; only the chunk holding its trunk hangs a nest, and only inside itself. */
    static void hang(WorldGenLevel level, Trees.Species species, int minX, int minZ, int x, int ground, int z) {
        if (!Settings.beehives() || !HOSTS.contains(species) || x < minX || x > minX + 15 || z < minZ || z > minZ + 15) return;
        Random random = new Random(Noise.mix(level.getSeed(), x, z, 53));
        if (random.nextInt(ONE_IN) != 0) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<BlockPos> spots = new ArrayList<>();
        for (int px = Math.max(minX, x - 3); px <= Math.min(minX + 15, x + 3); px++) {
            for (int pz = Math.max(minZ, z - 3); pz <= Math.min(minZ + 14, z + 3); pz++) {
                for (int y = ground + 2; y < ground + 14; y++) {
                    if (!level.getBlockState(pos.set(px, y, pz)).isAir()) continue;
                    // hung under the crown, open to the south, against a log
                    if (!level.getBlockState(pos.set(px, y + 1, pz)).is(BlockTags.LEAVES)) continue;
                    if (!level.getBlockState(pos.set(px, y, pz + 1)).isAir()) continue;
                    if (level.getBlockState(pos.set(px - 1, y, pz)).is(BlockTags.LOGS)
                            || level.getBlockState(pos.set(px + 1, y, pz)).is(BlockTags.LOGS)
                            || level.getBlockState(pos.set(px, y, pz - 1)).is(BlockTags.LOGS)) {
                        spots.add(new BlockPos(px, y, pz));
                    }
                }
            }
        }
        if (spots.isEmpty()) return;
        BlockPos spot = spots.get(random.nextInt(spots.size()));
        level.setBlock(spot, Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.FACING, Direction.SOUTH), 2);
        if (level.getBlockEntity(spot) instanceof BeehiveBlockEntity nest) {
            for (int i = 2 + random.nextInt(2); i > 0; i--) {
                CompoundTag bee = new CompoundTag();
                bee.putString("id", "minecraft:bee");
                nest.storeBee(bee, random.nextInt(599), false);
            }
        }
    }
}
