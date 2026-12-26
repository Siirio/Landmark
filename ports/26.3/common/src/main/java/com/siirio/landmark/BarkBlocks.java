package com.siirio.landmark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.BlockHitResult;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The wood shapes the trees are built from: stairs, slabs, walls, fences and trapdoors wearing a log's bark. They
 * keep the form the tree gave them, carry the log's name and drop part of a log (see the loot tables).
 */
final class BarkBlocks {
    private BarkBlocks() {
    }

    static void register(BiConsumer<String, Supplier<Object>> blocks) {
        Object[][] woods = {{"oak_wood", Blocks.OAK_LOG}, {"birch_wood", Blocks.BIRCH_LOG},
                {"spruce_wood", Blocks.SPRUCE_LOG}, {"jungle_wood", Blocks.JUNGLE_LOG},
                {"acacia_wood", Blocks.ACACIA_LOG}, {"cherry_wood", Blocks.CHERRY_LOG},
                {"mangrove_wood", Blocks.MANGROVE_LOG}, {"stripped_birch_wood", Blocks.STRIPPED_BIRCH_LOG},
                {"mushroom_stem", Blocks.MUSHROOM_STEM}};
        for (Object[] wood : woods) {
            String name = (String) wood[0];
            Block log = (Block) wood[1];
            blocks.accept(name + "_stairs", () -> new Stairs(log));
            blocks.accept(name + "_slab", () -> new Slab(log));
            blocks.accept(name + "_wall", () -> new Wall(log));
            blocks.accept(name + "_fence", () -> new Fence(log));
            blocks.accept(name + "_trapdoor", () -> new Trapdoor(log));
        }
    }

    /** A state written as {@code name[property=value,...]}, as trees.bin holds them. */
    static BlockState state(String written) {
        int open = written.indexOf('[');
        Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(Landmark.ID,
                written.substring(0, open))).orElse(null);
        if (block == null) throw new IllegalStateException("Unknown tree block " + written);
        BlockState state = block.defaultBlockState();
        for (String pair : written.substring(open + 1, written.length() - 1).split(",")) {
            if (pair.isEmpty()) continue;
            String[] entry = pair.split("=");
            state = with(state, state.getBlock().getStateDefinition().getProperty(entry[0]), entry[1]);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        if (property == null) throw new IllegalStateException("No such property on " + state);
        return state.setValue(property, property.getValue(value).orElseThrow(
                () -> new IllegalStateException("Bad value " + value + " on " + state)));
    }

    private static BlockBehaviour.Properties like(Block log) {
        // a log picks its map colour by its axis, which these shapes do not have
        return BlockBehaviour.Properties.ofFullCopy(log).mapColor(log.defaultMapColor());
    }

    private static final class Stairs extends StairBlock {
        private final Block log;

        Stairs(Block log) {
            super(log.defaultBlockState(), like(log));
            this.log = log;
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level,
                                      BlockPos pos, BlockPos from) {
            return state;
        }

        @Override
        public String getDescriptionId() {
            return log.getDescriptionId();
        }
    }

    private static final class Slab extends SlabBlock {
        private final Block log;

        Slab(Block log) {
            super(like(log));
            this.log = log;
        }

        @Override
        public String getDescriptionId() {
            return log.getDescriptionId();
        }
    }

    private static final class Wall extends WallBlock {
        private final Block log;

        Wall(Block log) {
            super(like(log));
            this.log = log;
        }

        // an arm only ever lets go, when its neighbour is gone; it never reaches for a new one
        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level,
                                      BlockPos pos, BlockPos from) {
            if (!other.isAir() || side.getAxis().isVertical()) return state;
            return state.setValue(switch (side) {
                case NORTH -> NORTH_WALL;
                case SOUTH -> SOUTH_WALL;
                case WEST -> WEST_WALL;
                default -> EAST_WALL;
            }, WallSide.NONE);
        }

        @Override
        public String getDescriptionId() {
            return log.getDescriptionId();
        }
    }

    private static final class Fence extends FenceBlock {
        private final Block log;

        Fence(Block log) {
            super(like(log));
            this.log = log;
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level,
                                      BlockPos pos, BlockPos from) {
            if (!other.isAir() || side.getAxis().isVertical()) return state;
            return state.setValue(switch (side) {
                case NORTH -> NORTH;
                case SOUTH -> SOUTH;
                case WEST -> WEST;
                default -> EAST;
            }, false);
        }

        @Override
        public String getDescriptionId() {
            return log.getDescriptionId();
        }
    }

    private static final class Trapdoor extends TrapDoorBlock {
        private final Block log;

        Trapdoor(Block log) {
            super(BlockSetType.OAK, like(log));
            this.log = log;
        }

        // part of a branch, not a door: nothing swings it
        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                   BlockHitResult hit) {
            return InteractionResult.PASS;
        }

        @Override
        protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
                                    boolean moved) {
        }

        @Override
        public String getDescriptionId() {
            return log.getDescriptionId();
        }
    }
}
