package com.siirio.landmark;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;

/** The dragon fight's pillars: the same ten fading towers in every world, as the preview shows them. */
public final class Arena {
    private Arena() {
    }

    public static List<SpikeFeature.EndSpike> spikes(long key) {
        List<SpikeFeature.EndSpike> spikes = new ArrayList<>(10);
        for (int[] spike : EndArena.spikes()) {
            spikes.add(new SpikeFeature.EndSpike(spike[0], spike[1], spike[2], spike[3], false));
        }
        return spikes;
    }
}
