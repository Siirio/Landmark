package com.siirio.landmark;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The leaf each tree family places. Only vanilla blocks, so resource packs and shaders treat them as any other
 * leaves; the colour of a dyed biome is that biome's foliage colour.
 */
enum Leaf {
    OAK(Blocks.OAK_LEAVES), BIRCH(Blocks.BIRCH_LEAVES), SPRUCE(Blocks.SPRUCE_LEAVES), JUNGLE(Blocks.JUNGLE_LEAVES),
    DARK_OAK(Blocks.DARK_OAK_LEAVES), ACACIA(Blocks.ACACIA_LEAVES), MANGROVE(Blocks.MANGROVE_LEAVES),
    CHERRY(Blocks.CHERRY_LEAVES),
    // oak leaves take the biome's foliage colour, which birch and spruce do not
    AUTUMN(Blocks.OAK_LEAVES), JACARANDA(Blocks.OAK_LEAVES), CRIMSON(Blocks.OAK_LEAVES), SILVER(Blocks.OAK_LEAVES),
    AMBER(Blocks.OAK_LEAVES), LARCH(Blocks.OAK_LEAVES), FROST(Blocks.OAK_LEAVES), BONSAI(Blocks.OAK_LEAVES);

    private final Block block;

    Leaf(Block block) {
        this.block = block;
    }

    BlockState state() {
        return Materials.leaves(block);
    }
}
