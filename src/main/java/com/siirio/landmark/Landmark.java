package com.siirio.landmark;

import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Landmark.ID)
public final class Landmark {
    public static final String ID = "landmark";

    private static final DeferredRegister<Codec<? extends DensityFunction>> DENSITY =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ID);
    private static final DeferredRegister<Codec<? extends SurfaceRules.RuleSource>> RULES =
            DeferredRegister.create(Registries.MATERIAL_RULE, ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    public static final RegistryObject<Block> PALE_STRAND = BLOCKS.register("pale_strand", () -> new VineBlock(
            BlockBehaviour.Properties.of().replaceable().noCollission().strength(.2F).sound(SoundType.VINE)
                    .pushReaction(PushReaction.DESTROY)));

    public Landmark() {
        Settings.register();
        DENSITY.register("terrain", () -> TerrainFunction.KEY_CODEC.codec());
        RULES.register("terrain", () -> TerrainSurface.CODEC.codec());
        FEATURES.register("forest", ForestFeature::new);
        FEATURES.register("strands", StrandFeature::new);
        FEATURES.register("chorus", ChorusFeature::new);
        FEATURES.register("crystal_grotto", GrottoFeature::new);
        ITEMS.register("pale_strand", () -> new BlockItem(PALE_STRAND.get(), new Item.Properties()));
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        DENSITY.register(bus);
        RULES.register(bus);
        FEATURES.register(bus);
        BarkBlocks.register(BLOCKS);
        BarkBlocks.items(ITEMS);
        ModLeaves.register(BLOCKS, ITEMS);
        Saplings.register(bus, BLOCKS, ITEMS);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((InterModEnqueueEvent event) -> TreeChopShapes.send(BarkBlocks.stripped()));
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> LocateLandmark.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            Terrain.clear();
            Variants.clear();
        });
    }
}
