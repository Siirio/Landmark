package com.siirio.landmark;

import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** The mod itself, free of any loader: each loader hands in its registry events and server lifecycle. */
public final class Landmark {
    public static final String ID = "landmark";
    /** The running server, or null. */
    public static volatile MinecraftServer server;

    private Landmark() {
    }

    /** The registries in the order they must be filled: blocks before the items that show them. */
    public static final java.util.List<ResourceKey<? extends Registry<?>>> REGISTRIES = java.util.List.of(
            Registries.BLOCK, Registries.ITEM, Registries.DENSITY_FUNCTION_TYPE, Registries.MATERIAL_RULE,
            Registries.FEATURE);

    public static Supplier<net.minecraft.world.level.block.Block> strand() {
        return () -> BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, "pale_strand"));
    }

    /** Adds this mod's entries of one registry. */
    public static void register(ResourceKey<? extends Registry<?>> registry, BiConsumer<String, Supplier<Object>> add) {
        if (registry == Registries.BLOCK) {
            add.accept("pale_strand", () -> new VineBlock(BlockBehaviour.Properties.of().replaceable().noCollission()
                    .strength(.2F).sound(SoundType.VINE).pushReaction(PushReaction.DESTROY)));
            BarkBlocks.register(add);
        } else if (registry == Registries.ITEM) {
            add.accept("pale_strand", () -> new BlockItem(strand().get(), new Item.Properties()));
        } else if (registry == Registries.DENSITY_FUNCTION_TYPE) {
            add.accept("terrain", () -> TerrainFunction.KEY_CODEC.codec());
        } else if (registry == Registries.MATERIAL_RULE) {
            add.accept("terrain", () -> TerrainSurface.CODEC.codec());
        } else if (registry == Registries.FEATURE) {
            add.accept("forest", ForestFeature::new);
            add.accept("strands", StrandFeature::new);
            add.accept("chorus", ChorusFeature::new);
            add.accept("crystal_grotto", GrottoFeature::new);
        }
    }

    public static void commands(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher) {
        LocateLandmark.register(dispatcher);
    }

    public static void stopped() {
        server = null;
        Terrain.clear();
        Variants.clear();
    }
}
