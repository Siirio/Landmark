package com.siirio.landmark;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Other mods' trees take the approved shapes out of their own blocks, with what their own trees carried: fruit, sap,
 * cones, moss, mushrooms, nests. Whatever places one of their tree features is served here, sapling or world alike;
 * structures built from saved blocks are left as they are.
 */
public final class ModTrees {
    /** Air a tree needs straight above its root. */
    private static final int HEADROOM = 6;

    private enum Carries { NOTHING, APPLES, CHERRIES, CHERRIES_AND_NEST, PINECONES, MOSS, HEART, MUSHROOMS, DATES, DATES_AND_NEST,
            STARS, ASH_VINES, OVERGROWN_VINES, ROOTS_HANGING, ROOTED }

    private record Tree(String species, Carries carries) {
    }

    private static final Map<ResourceLocation, Tree> FEATURES = Map.ofEntries(
            tree("vinery:apple", "vinery_apple", Carries.APPLES),
            tree("vinery:apple_variant", "vinery_apple", Carries.APPLES),
            tree("vinery:dark_cherry", "vinery_cherry", Carries.CHERRIES),
            tree("vinery:dark_cherry_variant", "vinery_cherry", Carries.CHERRIES_AND_NEST),
            tree("minecraft:pale_oak", "pale_oak", Carries.MOSS),
            tree("minecraft:pale_oak_bonemeal", "pale_oak", Carries.NOTHING),
            tree("minecraft:pale_oak_creaking", "pale_oak", Carries.HEART),
            tree("minecraft:yellow_poplar", "yellow_poplar", Carries.MUSHROOMS),
            tree("minecraft:orange_poplar", "orange_poplar", Carries.MUSHROOMS),
            tree("minecraft:red_poplar", "red_poplar", Carries.MUSHROOMS),
            tree("blastfromthepast:cedar_tree", "cedar", Carries.PINECONES),
            tree("blastfromthepast:rusty_cedar_tree", "rusty_cedar", Carries.PINECONES),
            tree("wildscapes:cypress", "cypress", Carries.NOTHING),
            tree("spawn:date_tree", "date_palm", Carries.DATES),
            tree("spawn:date_tree_bees", "date_palm", Carries.DATES_AND_NEST),
            tree("beachparty:palm_tree", "beach_palm", Carries.NOTHING),
            tree("alexscaves:pewen_tree", "pewen", Carries.NOTHING),
            tree("alexscaves:ancient_tree", "ancient", Carries.STARS),
            tree("alexscaves:giant_ancient_tree", "ancient", Carries.STARS),
            tree("alexscaves:thornwood_tree", "thornwood", Carries.NOTHING),
            tree("alexscaves:thornwood_tree_with_branches", "thornwood", Carries.NOTHING),
            tree("the_sift:ash_willow_tree", "ash_willow", Carries.ASH_VINES),
            tree("the_sift:overgrown_willow_tree", "overgrown_willow", Carries.OVERGROWN_VINES),
            tree("luminous_nether:ash_tree", "nether_ash", Carries.ROOTS_HANGING),
            tree("luminous_nether:ash_tree_2", "nether_ash", Carries.ROOTS_HANGING),
            tree("luminous_nether:sapling_ash_tree", "nether_ash", Carries.ROOTS_HANGING),
            tree("asterion:giant_dead_tree", "dead", Carries.NOTHING),
            tree("netherexp:brain_tree", "brain", Carries.NOTHING),
            tree("primal:thorny_acacia", "thorny_acacia", Carries.NOTHING),
            tree("minecraft:azalea_tree", "azalea", Carries.ROOTED));

    /** The leaf block of each species, as {@code L:species} names it in mod_trees.bin. */
    private static final Map<String, String> LEAVES = Map.ofEntries(
            Map.entry("vinery_apple", "vinery:apple_leaves"),
            Map.entry("vinery_cherry", "vinery:dark_cherry_leaves"),
            Map.entry("pale_oak", "minecraft:pale_oak_leaves"),
            Map.entry("yellow_poplar", "minecraft:yellow_poplar_leaves"),
            Map.entry("orange_poplar", "minecraft:orange_poplar_leaves"),
            Map.entry("red_poplar", "minecraft:red_poplar_leaves"),
            Map.entry("cedar", "blastfromthepast:cedar_leaves"),
            Map.entry("rusty_cedar", "blastfromthepast:cedar_leaves"),
            Map.entry("cypress", "wildscapes:cypress_leaves"),
            Map.entry("date_palm", "spawn:date_leaves"),
            Map.entry("beach_palm", "beachparty:palm_leaves"),
            Map.entry("pewen", "landmark:pewen_needles"),
            Map.entry("ancient", "alexscaves:ancient_leaves"),
            Map.entry("thornwood", "landmark:thornwood_twigs"),
            Map.entry("ash_willow", "the_sift:ash_willow_foliage"),
            Map.entry("overgrown_willow", "the_sift:overgrown_willow_foliage"),
            Map.entry("nether_ash", "luminous_nether:ash_leaves"),
            Map.entry("brain", "landmark:cerebrage_leaves"),
            Map.entry("thorny_acacia", "primal:thorny_acacia_leaves"),
            Map.entry("azalea", "minecraft:azalea_leaves"),
            Map.entry("azalea_flowering", "minecraft:flowering_azalea_leaves"));

    private ModTrees() {
    }

    private static Map.Entry<ResourceLocation, Tree> tree(String feature, String species, Carries carries) {
        return Map.entry(new ResourceLocation(feature), new Tree(species, carries));
    }

    /** Null when the feature is not one we replace; otherwise whether our tree grew. */
    public static Boolean grow(ConfiguredFeature<?, ?> feature, WorldGenLevel level, RandomSource random, BlockPos pos) {
        ResourceLocation id = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getKey(feature);
        Tree tree = id == null ? null : FEATURES.get(id);
        if (tree == null) return null;
        if (!hasRoom(level, pos)) return false;
        Canvas canvas = new Canvas(level, pos.getX() >> 4 << 4, pos.getZ() >> 4 << 4, level.getSeed());
        canvas.margin = 16;
        canvas.random = new Random(random.nextLong());
        canvas.placed = new ArrayList<>();
        Templates.grow(canvas, "mod/" + tree.species(), pos.getX(), pos.getY(), pos.getZ());
        hang(level, tree.carries(), canvas.placed, pos, random);
        return true;
    }

    private static boolean hasRoom(WorldGenLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (ground.is(BlockTags.LOGS) || !ground.isFaceSturdy(level, below, Direction.UP)) return false;
        for (int y = 1; y <= HEADROOM; y++) {
            BlockState above = level.getBlockState(pos.above(y));
            if (!above.isAir() && !above.canBeReplaced() && !above.is(BlockTags.LEAVES)) return false;
        }
        return true;
    }

    /** The state of another mod's leaf or log named in a shape; null for any other name. */
    static BlockState state(String name) {
        if (name.startsWith("L:")) {
            String species = name.substring(2);
            String leaf = LEAVES.get(species);
            if (leaf == null) return null;
            BlockState state = block(leaf).orElse(Blocks.OAK_LEAVES).defaultBlockState();
            // kept until a log reaches it: the shape turns it natural where one does
            state = with(state, "persistent", "true");
            state = with(state, "distance_9", "1");
            if (leaf.startsWith("blastfromthepast:")) {
                state = with(with(state, "snowy", "true"), "rusty", Boolean.toString(species.startsWith("rusty")));
            }
            return state;
        }
        ResourceLocation log = BarkBlocks.MOD_LOGS.get(name);
        if (log == null) return null;
        return block(log.toString()).orElse(Blocks.OAK_LOG).defaultBlockState();
    }

    private static Optional<Block> block(String id) {
        ResourceLocation key = new ResourceLocation(id);
        return ForgeRegistries.BLOCKS.containsKey(key)
                ? Optional.ofNullable(ForgeRegistries.BLOCKS.getValue(key)) : Optional.empty();
    }

    /** The state with a property of that name set, or unchanged where it has no such property or value. */
    private static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? state : set(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(state);
    }

    private static void hang(WorldGenLevel level, Carries carries, List<BlockPos> placed, BlockPos root,
                             RandomSource random) {
        List<BlockPos> leaves = new ArrayList<>();
        List<BlockPos> logs = new ArrayList<>();
        for (BlockPos pos : placed) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LeavesBlock) leaves.add(pos);
            // whole logs only: the stairs and walls of a branch are tagged as logs too
            else if (BarkBlocks.MOD_LOGS.values().stream()
                    .anyMatch(id -> id.equals(ForgeRegistries.BLOCKS.getKey(state.getBlock())))) logs.add(pos);
        }
        switch (carries) {
            case NOTHING -> {
            }
            case APPLES -> fruit(level, leaves, random, "can_grow_apples", 3, 13);
            case CHERRIES -> fruit(level, leaves, random, "can_grow_cherries", 4, 15);
            case CHERRIES_AND_NEST -> {
                fruit(level, leaves, random, "can_grow_cherries", 4, 15);
                if (random.nextInt(20) == 0) nest(level, leaves, random);
            }
            case PINECONES -> {
                sap(level, logs, root, random);
                under(level, leaves, random, "blastfromthepast:pinecone", 0.14F);
            }
            case MOSS -> under(level, leaves, random, "minecraft:pale_hanging_moss", 0.15F);
            case HEART -> {
                under(level, leaves, random, "minecraft:pale_hanging_moss", 0.15F);
                heart(level, logs, random);
            }
            case MUSHROOMS -> {
                if (random.nextFloat() < 0.4F) beside(level, logs, root, random, "minecraft:shelf_mushroom", 1 + random.nextInt(2));
            }
            case DATES -> dates(level, leaves, logs, root, random);
            case DATES_AND_NEST -> {
                dates(level, leaves, logs, root, random);
                nest(level, leaves, random);
            }
            case STARS -> under(level, leaves, random, "alexscaves:tree_star", 0.03F);
            case ASH_VINES -> vines(level, leaves, random, "the_sift:ash_willow_vines");
            case OVERGROWN_VINES -> vines(level, leaves, random, "the_sift:overgrown_willow_vines");
            case ROOTS_HANGING -> under(level, leaves, random, "luminous_nether:ash_vines", 0.12F);
            case ROOTED -> level.setBlock(root.below(), Blocks.ROOTED_DIRT.defaultBlockState(), 2);
        }
    }

    /** Short strands down the open sides of the crown, each ending in the vine's tip. */
    private static void vines(WorldGenLevel level, List<BlockPos> leaves, RandomSource random, String id) {
        block(id).ifPresent(vine -> {
            for (BlockPos leaf : leaves) {
                Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                BlockPos top = leaf.relative(side);
                if (random.nextFloat() >= 0.12F || !level.getBlockState(top).isAir()) continue;
                String face = side.getOpposite().getName();
                int length = 1 + random.nextInt(3);
                for (int i = 0; i < length && level.getBlockState(top.below(i)).isAir(); i++) {
                    BlockState state = with(vine.defaultBlockState(), face, "true");
                    if (i == length - 1) state = with(state, face + "_bottom", "true");
                    level.setBlock(top.below(i), state, 2 | 16);
                }
            }
        });
    }

    private static void fruit(WorldGenLevel level, List<BlockPos> leaves, RandomSource random, String property,
                              int chances, int of) {
        for (BlockPos pos : leaves) {
            if (random.nextInt(of) < chances) level.setBlock(pos, with(level.getBlockState(pos), property, "true"), 2 | 16);
        }
    }

    /** Up to two open trunk logs of a cedar are the sappy one. */
    private static void sap(WorldGenLevel level, List<BlockPos> logs, BlockPos root, RandomSource random) {
        block("blastfromthepast:sappy_cedar_log").ifPresent(sappy -> {
            List<BlockPos> open = new ArrayList<>(logs.stream()
                    .filter(pos -> pos.getY() > root.getY() + 1 && level.getBlockState(pos.north()).isAir()).toList());
            Collections.shuffle(open, new Random(random.nextLong()));
            for (BlockPos pos : open.subList(0, Math.min(2, open.size()))) {
                level.setBlock(pos, sappy.defaultBlockState(), 2 | 16);
            }
        });
    }

    private static void under(WorldGenLevel level, List<BlockPos> leaves, RandomSource random, String id, float chance) {
        block(id).ifPresent(hung -> {
            BlockState state = with(hung.defaultBlockState(), "hanging", "true");
            for (BlockPos pos : leaves) {
                if (random.nextFloat() < chance && level.getBlockState(pos.below()).isAir()) {
                    level.setBlock(pos.below(), state, 2 | 16);
                }
            }
        });
    }

    /** Hangs {@code count} of a block on the side of trunk logs, facing whichever way lets it stay. */
    private static void beside(WorldGenLevel level, List<BlockPos> logs, BlockPos root, RandomSource random, String id,
                               int count) {
        block(id).ifPresent(hung -> {
            List<BlockPos> trunk = new ArrayList<>(logs.stream().filter(pos -> pos.getY() > root.getY()).toList());
            Collections.shuffle(trunk, new Random(random.nextLong()));
            int left = count;
            for (BlockPos log : trunk) {
                if (left == 0) return;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos at = log.relative(side);
                    if (!level.getBlockState(at).isAir()) continue;
                    Optional<BlockState> state = Direction.Plane.HORIZONTAL.stream()
                            .map(facing -> with(hung.defaultBlockState(), "facing", facing.getName()))
                            .filter(candidate -> candidate.canSurvive(level, at))
                            .findFirst();
                    if (state.isEmpty()) continue;
                    level.setBlock(at, state.get(), 2 | 16);
                    left--;
                    break;
                }
            }
        });
    }

    private static void dates(WorldGenLevel level, List<BlockPos> leaves, List<BlockPos> logs, BlockPos root,
                              RandomSource random) {
        int top = logs.stream().mapToInt(BlockPos::getY).max().orElse(root.getY());
        beside(level, logs.stream().filter(pos -> pos.getY() >= top - 2).toList(), root, random, "spawn:date_bunch",
                2 + random.nextInt(2));
        under(level, leaves, random, "spawn:dangling_date_leaves", 0.1F);
    }

    /** One trunk log, with wood above and below it, holds the creaking heart. */
    private static void heart(WorldGenLevel level, List<BlockPos> logs, RandomSource random) {
        List<BlockPos> inside = logs.stream().filter(pos -> logs.contains(pos.above()) && logs.contains(pos.below())).toList();
        if (inside.isEmpty()) return;
        block("minecraft:creaking_heart").ifPresent(heart -> level.setBlock(inside.get(random.nextInt(inside.size())),
                with(heart.defaultBlockState(), "natural", "true"), 2 | 16));
    }

    /** A bee nest under a leaf, against a log. */
    private static void nest(WorldGenLevel level, List<BlockPos> leaves, RandomSource random) {
        List<BlockPos> spots = leaves.stream().map(BlockPos::below)
                .filter(pos -> level.getBlockState(pos).isAir() && level.getBlockState(pos.south()).isAir()
                        && Direction.Plane.HORIZONTAL.stream()
                        .anyMatch(side -> level.getBlockState(pos.relative(side)).is(BlockTags.LOGS)))
                .toList();
        if (spots.isEmpty()) return;
        BlockPos spot = spots.get(random.nextInt(spots.size()));
        level.setBlock(spot, with(Blocks.BEE_NEST.defaultBlockState(), "facing", "south"), 2);
        if (level.getBlockEntity(spot) instanceof BeehiveBlockEntity nest) {
            for (int i = 2 + random.nextInt(2); i > 0; i--) {
                CompoundTag bee = new CompoundTag();
                bee.putString("id", "minecraft:bee");
                nest.storeBee(bee, random.nextInt(599), false);
            }
        }
    }
}
