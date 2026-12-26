package com.siirio.landmark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.OakTreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.level.SaplingGrowTreeEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Saplings grow the mod's own trees: vanilla ones the overhauled shapes of their wood, and one new sapling for each
 * tree vanilla has none for. A new sapling drops from leaves in the biomes where its tree grows.
 */
final class Saplings {
    private static final String[] NEW = {"maple", "willow", "weeping_cherry", "palm", "baobab", "cypress",
            "stone_pine", "jacaranda"};
    /** One leaf block in this many gives up a sapling, as often as an oak's. */
    private static final int RARITY = 20;
    /** Air a tree needs straight above its sapling. */
    private static final int HEADROOM = 6;

    private static final List<RegistryObject<Block>> BLOCKS = new ArrayList<>();
    private static final List<RegistryObject<Item>> ITEMS = new ArrayList<>();

    private Saplings() {
    }

    static void register(IEventBus bus, DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        for (String species : NEW) {
            RegistryObject<Block> block = blocks.register(species + "_sapling", () -> new Sapling(species));
            BLOCKS.add(block);
            ITEMS.add(items.register(species + "_sapling", () -> new BlockItem(block.get(), new Item.Properties())));
        }
        DeferredRegister<Codec<? extends IGlobalLootModifier>> loot =
                DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Landmark.ID);
        loot.register("saplings", () -> Drops.CODEC);
        loot.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) ITEMS.forEach(item -> event.accept(item.get()));
        });
        MinecraftForge.EVENT_BUS.addListener(Saplings::vanilla);
    }

    /** A vanilla sapling about to grow: ours grows instead. */
    private static void vanilla(SaplingGrowTreeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        BlockPos square = square(level, pos, state.getBlock());
        int roll = event.getRandomSource().nextInt(8);
        String species;
        if (state.is(Blocks.OAK_SAPLING)) species = roll == 0 ? "grand_oak" : roll == 1 ? "split_oak" : "oak";
        else if (state.is(Blocks.BIRCH_SAPLING)) species = roll < 3 ? "young_birch" : roll < 6 ? "tall_birch" : "aspen";
        else if (state.is(Blocks.SPRUCE_SAPLING)) {
            species = square != null ? "redwood" : roll == 0 ? "wind_pine" : roll == 1 ? "snowy_spruce" : "tall_spruce";
        } else if (state.is(Blocks.JUNGLE_SAPLING)) species = square != null ? "kapok" : "vine_tree";
        else if (state.is(Blocks.ACACIA_SAPLING)) species = "acacia";
        else if (state.is(Blocks.DARK_OAK_SAPLING) && square != null) species = "twisted_oak";
        else if (state.is(Blocks.CHERRY_SAPLING)) species = "cherry";
        else if (state.is(Blocks.MANGROVE_PROPAGULE)) species = "mangrove";
        else return;
        event.setResult(Event.Result.DENY);
        grow(level, pos, square, species, event.getRandomSource());
    }

    /** The corner of the 2x2 of one sapling that holds pos, or null. */
    private static BlockPos square(ServerLevel level, BlockPos pos, Block sapling) {
        for (int dx = -1; dx <= 0; dx++) {
            for (int dz = -1; dz <= 0; dz++) {
                BlockPos corner = pos.offset(dx, 0, dz);
                if (level.getBlockState(corner).is(sapling) && level.getBlockState(corner.east()).is(sapling)
                        && level.getBlockState(corner.south()).is(sapling)
                        && level.getBlockState(corner.east().south()).is(sapling)) return corner;
            }
        }
        return null;
    }

    /** Draws the tree over the sapling (or over its square), and leaves it planted where there is no room. */
    private static void grow(ServerLevel level, BlockPos pos, BlockPos square, String species, RandomSource random) {
        for (int y = 1; y <= HEADROOM; y++) {
            BlockState above = level.getBlockState(pos.above(y));
            if (!above.isAir() && !above.canBeReplaced() && !above.is(BlockTags.LEAVES)) return;
        }
        BlockPos root = square != null ? square : pos;
        if (square != null) {
            for (BlockPos each : new BlockPos[]{square, square.east(), square.south(), square.east().south()}) {
                level.setBlock(each, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        Canvas canvas = new Canvas(level, root.getX() >> 4 << 4, root.getZ() >> 4 << 4, level.getSeed());
        canvas.margin = Templates.REACH + 16;
        canvas.random = new Random(random.nextLong());
        Templates.grow(canvas, species, root.getX(), root.getY(), root.getZ());
    }

    private static final class Sapling extends SaplingBlock {
        private final String species;

        Sapling(String species) {
            // the grower is never asked: advanceTree is ours
            super(new OakTreeGrower(), BlockBehaviour.Properties.copy(Blocks.OAK_SAPLING));
            this.species = species;
        }

        @Override
        public void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
            if (state.getValue(STAGE) == 0) level.setBlock(pos, state.cycle(STAGE), 4);
            else grow(level, pos, null, species, random);
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return super.mayPlaceOn(state, level, pos) || species.equals("palm") && state.is(BlockTags.SAND);
        }
    }

    /** Adds a new sapling to what broken or decaying leaves give, by the biome they stood in. */
    private static final class Drops extends LootModifier {
        static final Codec<Drops> CODEC = RecordCodecBuilder.create(
                instance -> codecStart(instance).apply(instance, Drops::new));

        private Drops(LootItemCondition[] conditions) {
            super(conditions);
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            if (state == null || origin == null || !state.is(BlockTags.LEAVES)) return loot;
            ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
            if (tool != null && (tool.is(Items.SHEARS)
                    || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0)) return loot;
            if (context.getRandom().nextInt(RARITY) != 0) return loot;
            var biome = context.getLevel().getBiome(BlockPos.containing(origin)).unwrapKey().orElse(null);
            Forest forest = biome == null ? null : Variants.forestOf(biome);
            if (forest == null) return loot;
            List<Item> grown = new ArrayList<>();
            for (int i = 0; i < NEW.length; i++) {
                for (Object species : forest.species()) {
                    if (species == Trees.named(NEW[i])) grown.add(ITEMS.get(i).get());
                }
            }
            if (!grown.isEmpty()) loot.add(new ItemStack(grown.get(context.getRandom().nextInt(grown.size()))));
            return loot;
        }

        @Override
        public Codec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }
}
