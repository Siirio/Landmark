package com.siirio.landmark;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

/** Obsidian growing lighter as the End's towers dissolve into the void. */
@Mod.EventBusSubscriber(modid = "landmark", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EndBlocks {
    static final Block[] FADED = new Block[5];

    private EndBlocks() {
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.BLOCKS, helper -> {
            for (int i = 0; i < FADED.length; i++) {
                FADED[i] = new Block(BlockBehaviour.Properties.copy(Blocks.OBSIDIAN));
                helper.register(new ResourceLocation("landmark", "faded_obsidian_" + (i + 1)), FADED[i]);
            }
        });
    }

    @Mod.EventBusSubscriber(modid = "landmark", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Colors {
        private Colors() {
        }

        /** From obsidian towards pale violet; the grey texture under it is lighter than white. */
        @SubscribeEvent
        public static void colors(RegisterColorHandlersEvent.Block event) {
            for (int i = 0; i < FADED.length; i++) {
                double t = (i + 1) / 5.0;
                int colour = channel(28, 120, t) << 16 | channel(20, 100, t) << 8 | channel(44, 165, t);
                event.register((state, level, pos, tint) -> colour, FADED[i]);
            }
        }

        private static int channel(int from, int to, double t) {
            return (int) Math.min(255, (from + (to - from) * t) * 255 / 226);
        }
    }
}
