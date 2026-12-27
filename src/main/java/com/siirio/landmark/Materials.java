package com.siirio.landmark;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Preview material id to block. Null leaves the block to the biome's own surface rules. */
final class Materials {
    private Materials() {
    }

    private static BlockState[] table;

    static BlockState get(int material) {
        BlockState[] t = table;
        if (t == null) table = t = build();
        return t[material & 127];
    }

    static BlockState leaves(net.minecraft.world.level.block.Block block) {
        return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Facing east, south, west, north; from 4 on upside down. */
    private static BlockState stair(net.minecraft.world.level.block.Block block, int i) {
        Direction facing = new Direction[]{Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH}[i % 4];
        return block.defaultBlockState().setValue(StairBlock.FACING, facing)
                .setValue(StairBlock.HALF, i < 4 ? Half.BOTTOM : Half.TOP);
    }

    private static BlockState[] build() {
        BlockState[] t = new BlockState[128];
        var blocks = new Object[][]{
                {3, Blocks.STONE}, {4, Blocks.ANDESITE}, {5, Blocks.SANDSTONE}, {6, Blocks.SNOW_BLOCK}, {7, Blocks.SAND},
                {8, Blocks.WATER}, {9, Blocks.SMOOTH_SANDSTONE}, {10, Blocks.CUT_SANDSTONE}, {11, Blocks.TERRACOTTA},
                {12, Blocks.ORANGE_TERRACOTTA}, {13, Blocks.RED_TERRACOTTA}, {14, Blocks.WHITE_TERRACOTTA},
                {15, Blocks.MOSS_BLOCK}, {16, Blocks.OAK_LOG}, {17, Blocks.SPRUCE_PLANKS}, {20, Blocks.GRAVEL},
                {21, Blocks.PACKED_ICE}, {22, Blocks.CALCITE}, {23, Blocks.ANDESITE}, {25, Blocks.CALCITE},
                {26, Blocks.BASALT}, {27, Blocks.SMOOTH_BASALT}, {28, Blocks.RED_TERRACOTTA},
                {29, Blocks.YELLOW_TERRACOTTA}, {30, Blocks.WHITE_TERRACOTTA}, {31, Blocks.CYAN_TERRACOTTA},
                {32, Blocks.MAGENTA_TERRACOTTA}, {33, Blocks.CACTUS}, {37, Blocks.RED_MUSHROOM_BLOCK},
                {38, Blocks.MUSHROOM_STEM}, {42, Blocks.DANDELION}, {43, Blocks.PINK_TULIP},
                {44, Blocks.STRIPPED_DARK_OAK_LOG}, {70, Blocks.GRASS_BLOCK}, {71, Blocks.DIRT},
                {39, Blocks.AMETHYST_BLOCK}, {40, Blocks.SEA_LANTERN}, {41, Blocks.LAVA}, {45, Blocks.NETHERRACK},
                {46, Blocks.BLACKSTONE}, {47, Blocks.SOUL_SOIL}, {48, Blocks.BLACKSTONE}, {49, Blocks.CRIMSON_NYLIUM},
                {50, Blocks.WARPED_NYLIUM}, {51, Blocks.NETHER_WART_BLOCK}, {52, Blocks.WARPED_WART_BLOCK},
                {53, Blocks.SHROOMLIGHT}, {54, Blocks.GLOWSTONE}, {55, Blocks.END_STONE}, {56, Blocks.END_STONE},
                {57, Blocks.MUSHROOM_STEM}, {59, Blocks.PURPUR_BLOCK}, {60, Blocks.OBSIDIAN}, {61, Blocks.BONE_BLOCK},
                {62, Blocks.VERDANT_FROGLIGHT}, {63, Blocks.MOSS_BLOCK}, {64, Blocks.DRIPSTONE_BLOCK},
                {65, Blocks.DEEPSLATE}, {66, Blocks.GRANITE}, {67, Blocks.TUFF}, {68, Blocks.MOSSY_COBBLESTONE},
                {69, Blocks.BROWN_TERRACOTTA},
                {74, Blocks.BASALT}, {75, Blocks.SMOOTH_BASALT}, {76, Blocks.TUFF}, {79, Blocks.CALCITE},
                {80, Blocks.DIORITE}, {81, Blocks.YELLOW_TERRACOTTA}, {82, Blocks.DARK_OAK_LOG}, {83, Blocks.ANDESITE}, {84, Blocks.MUD_BRICKS},
                {90, Blocks.COBBLESTONE}, {91, Blocks.STRIPPED_OAK_LOG}, {92, Blocks.GRASS}, {93, Blocks.POPPY},
                {94, Blocks.OXEYE_DAISY}, {95, Blocks.CORNFLOWER},
                {96, Blocks.RED_CONCRETE}, {97, Blocks.DARK_OAK_PLANKS}, {98, Blocks.GRAVEL}};
        for (Object[] entry : blocks) {
            t[(Integer) entry[0]] = ((net.minecraft.world.level.block.Block) entry[1]).defaultBlockState();
        }
        for (int material : new int[]{18, 19, 35, 36, 77, 78}) t[material] = leaves(Blocks.OAK_LEAVES);
        t[34] = leaves(Blocks.CHERRY_LEAVES);
        // the standing stones' own shapes: ids as design/stones.py writes them
        t[99] = Blocks.POLISHED_DIORITE.defaultBlockState();
        for (int i = 0; i < 8; i++) {
            t[100 + i] = stair(Blocks.DIORITE_STAIRS, i);
            t[108 + i] = stair(Blocks.ANDESITE_STAIRS, i);
        }
        t[116] = Blocks.DIORITE_SLAB.defaultBlockState();
        // the ice roads' own blocks: ids as bake/ice.mjs writes them
        t[117] = Blocks.BLUE_ICE.defaultBlockState();
        t[118] = Blocks.ICE.defaultBlockState();
        t[119] = Blocks.BLACK_CONCRETE.defaultBlockState();
        t[120] = Blocks.WHITE_CONCRETE.defaultBlockState();
        t[121] = Blocks.GREEN_CONCRETE.defaultBlockState();
        t[122] = Blocks.SPRUCE_LOG.defaultBlockState();
        t[123] = leaves(Blocks.SPRUCE_LEAVES);
        return t;
    }
}
