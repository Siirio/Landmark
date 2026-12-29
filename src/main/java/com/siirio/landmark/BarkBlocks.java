package com.siirio.landmark;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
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
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * The wood shapes the trees are built from: stairs, slabs, walls, fences and trapdoors wearing a log's bark. They
 * keep the form the tree gave them, carry the log's name and drop themselves; crafting turns them into planks.
 * Other mods' woods get the same shapes; they behave as oak and take their log's name when that mod is installed.
 */
final class BarkBlocks {
    private static final Map<String, RegistryObject<Block>> ALL = new HashMap<>();
    /** The log of every other mod's wood, by the name its shapes carry. */
    static final Map<String, ResourceLocation> MOD_LOGS = Map.ofEntries(
            log("vinery_apple_wood", "vinery", "apple_log"),
            log("vinery_cherry_wood", "vinery", "dark_cherry_log"),
            log("pale_oak_wood", "minecraft", "pale_oak_log"),
            log("poplar_wood", "minecraft", "poplar_log"),
            log("cedar_wood", "blastfromthepast", "cedar_log"),
            log("cypress_wood", "wildscapes", "cypress_log"),
            log("date_palm_wood", "spawn", "date_log"),
            log("beach_palm_wood", "beachparty", "palm_log"),
            log("pewen_wood", "alexscaves", "pewen_log"),
            log("thorny_acacia_wood", "primal", "thorny_acacia_log"),
            log("thornwood_wood", "alexscaves", "thornwood_log"),
            log("ash_willow_wood", "the_sift", "ash_willow_log"),
            log("overgrown_willow_wood", "the_sift", "overgrown_willow_log"),
            log("withered_wood", "luminous_nether", "withered_log"),
            log("dead_wood", "asterion", "dead_wood"),
            log("claret_wood", "netherexp", "cerebrage_claret_stem"));

    private BarkBlocks() {
    }

    private static Map.Entry<String, ResourceLocation> log(String wood, String mod, String log) {
        return Map.entry(wood, new ResourceLocation(mod, log));
    }

    static void register(DeferredRegister<Block> blocks) {
        Object[][] woods = {{"oak_wood", Blocks.OAK_LOG}, {"birch_wood", Blocks.BIRCH_LOG},
                {"spruce_wood", Blocks.SPRUCE_LOG}, {"jungle_wood", Blocks.JUNGLE_LOG},
                {"acacia_wood", Blocks.ACACIA_LOG}, {"cherry_wood", Blocks.CHERRY_LOG},
                {"mangrove_wood", Blocks.MANGROVE_LOG}, {"stripped_birch_wood", Blocks.STRIPPED_BIRCH_LOG},
                {"mushroom_stem", Blocks.MUSHROOM_STEM}};
        for (Object[] wood : woods) {
            String name = (String) wood[0];
            Block log = (Block) wood[1];
            shapes(blocks, name, log, () -> log);
        }
        MOD_LOGS.keySet().stream().sorted()
                .forEach(name -> shapes(blocks, name, Blocks.OAK_LOG, () -> modLog(name)));
    }

    /** Shapes of one wood: they behave as {@code material} and carry the name of {@code log}. */
    private static void shapes(DeferredRegister<Block> blocks, String name, Block material, Supplier<Block> log) {
        add(blocks, name + "_stairs", () -> new Stairs(material, log));
        add(blocks, name + "_slab", () -> new Slab(material, log));
        add(blocks, name + "_wall", () -> new Wall(material, log));
        add(blocks, name + "_fence", () -> new Fence(material, log));
        add(blocks, name + "_trapdoor", () -> new Trapdoor(material, log));
    }

    /** Another mod's log, or oak where that mod is absent. */
    private static Block modLog(String name) {
        ResourceLocation id = MOD_LOGS.get(name);
        return ForgeRegistries.BLOCKS.containsKey(id) ? ForgeRegistries.BLOCKS.getValue(id) : Blocks.OAK_LOG;
    }

    /** The full log each shape is drawn as while it is being chopped. */
    static Map<Block, BlockState> stripped() {
        Map<String, Block> logs = Map.of("oak", Blocks.STRIPPED_OAK_LOG, "birch", Blocks.STRIPPED_BIRCH_LOG,
                "spruce", Blocks.STRIPPED_SPRUCE_LOG, "jungle", Blocks.STRIPPED_JUNGLE_LOG,
                "acacia", Blocks.STRIPPED_ACACIA_LOG, "cherry", Blocks.STRIPPED_CHERRY_LOG,
                "mangrove", Blocks.STRIPPED_MANGROVE_LOG, "mushroom", Blocks.MUSHROOM_STEM);
        Map<Block, BlockState> stripped = new HashMap<>();
        ALL.forEach((name, block) -> {
            String full = name.substring(0, name.lastIndexOf('_'));
            if (MOD_LOGS.containsKey(full)) {
                stripped.put(block.get(), strippedModLog(full).defaultBlockState());
                return;
            }
            String wood = name.startsWith("stripped_") ? name.substring("stripped_".length()) : name;
            stripped.put(block.get(), logs.get(wood.substring(0, wood.indexOf('_'))).defaultBlockState());
        });
        return stripped;
    }

    private static Block strippedModLog(String name) {
        ResourceLocation log = MOD_LOGS.get(name);
        ResourceLocation stripped = new ResourceLocation(log.getNamespace(), "stripped_" + log.getPath());
        return ForgeRegistries.BLOCKS.containsKey(stripped) ? ForgeRegistries.BLOCKS.getValue(stripped) : modLog(name);
    }

    /** The shapes are items too, so a broken or felled one can be carried and crafted. */
    static void items(DeferredRegister<Item> items) {
        ALL.forEach((name, block) -> items.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
    }

    private static void add(DeferredRegister<Block> blocks, String name, Supplier<Block> block) {
        ALL.put(name, blocks.register(name, block));
    }

    /** A state written as {@code name[property=value,...]}, as trees.bin holds them. */
    static BlockState state(String written) {
        int open = written.indexOf('[');
        RegistryObject<Block> block = ALL.get(written.substring(0, open));
        if (block == null) throw new IllegalStateException("Unknown tree block " + written);
        BlockState state = block.get().defaultBlockState();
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
        return BlockBehaviour.Properties.copy(log).mapColor(log.defaultMapColor());
    }

    private static final class Stairs extends StairBlock {
        private final Supplier<Block> log;

        Stairs(Block material, Supplier<Block> log) {
            super(material::defaultBlockState, like(material));
            this.log = log;
        }

        @Override
        public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level,
                                      BlockPos pos, BlockPos from) {
            return state;
        }

        @Override
        public String getDescriptionId() {
            return log.get().getDescriptionId();
        }
    }

    private static final class Slab extends SlabBlock {
        private final Supplier<Block> log;

        Slab(Block material, Supplier<Block> log) {
            super(like(material));
            this.log = log;
        }

        @Override
        public String getDescriptionId() {
            return log.get().getDescriptionId();
        }
    }

    private static final class Wall extends WallBlock {
        private final Supplier<Block> log;

        Wall(Block material, Supplier<Block> log) {
            super(like(material));
            this.log = log;
        }

        // an arm only ever lets go, when its neighbour is gone; it never reaches for a new one
        @Override
        public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level,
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
            return log.get().getDescriptionId();
        }
    }

    private static final class Fence extends FenceBlock {
        private final Supplier<Block> log;

        Fence(Block material, Supplier<Block> log) {
            super(like(material));
            this.log = log;
        }

        @Override
        public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level,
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
            return log.get().getDescriptionId();
        }
    }

    private static final class Trapdoor extends TrapDoorBlock {
        private final Supplier<Block> log;

        Trapdoor(Block material, Supplier<Block> log) {
            super(like(material), BlockSetType.OAK);
            this.log = log;
        }

        // part of a branch, not a door: nothing swings it
        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                     BlockHitResult hit) {
            return InteractionResult.PASS;
        }

        @Override
        public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
                                    boolean moved) {
        }

        @Override
        public String getDescriptionId() {
            return log.get().getDescriptionId();
        }
    }
}
