package com.siirio.landmark;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tints the vanilla vine texture pale for the strand. */
@Mod.EventBusSubscriber(modid = Landmark.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LandmarkClient {
    private static final int PALE = 0xDDE6C8;

    private LandmarkClient() {
    }

    @SubscribeEvent
    public static void blocks(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> PALE, Landmark.PALE_STRAND.get());
    }

    @SubscribeEvent
    public static void items(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> PALE, Landmark.PALE_STRAND.get());
    }
}
