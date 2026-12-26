package com.siirio.landmark;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;

/** Tints the vanilla vine texture pale for the strand. */
final class LandmarkClient {
    private static final int PALE = 0xFFDDE6C8;

    private LandmarkClient() {
    }

    static void listen(IEventBus bus) {
        bus.addListener((RegisterColorHandlersEvent.Block event) ->
                event.register((state, level, pos, tint) -> PALE, Landmark.strand().get()));
        bus.addListener((RegisterColorHandlersEvent.Item event) ->
                event.register((stack, tint) -> PALE, Landmark.strand().get()));
    }
}
