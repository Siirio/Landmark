package com.siirio.landmark;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;

/** Tints the vanilla vine texture pale for the strand. */
public final class LandmarkFabricClient implements ClientModInitializer {
    private static final int PALE = 0xFFDDE6C8;

    @Override
    public void onInitializeClient() {
        ColorProviderRegistry.BLOCK.register((state, level, pos, tint) -> PALE, Landmark.strand().get());
        ColorProviderRegistry.ITEM.register((stack, tint) -> PALE, Landmark.strand().get());
    }
}
