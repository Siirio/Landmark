package com.siirio.landmark;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;

/** The dragon fight's obsidian pillars, moved out to the rim of the sunken arena. */
public final class Arena {
    private Arena() {
    }

    public static List<SpikeFeature.EndSpike> spikes(long key) {
        RandomSource random = RandomSource.create(key);
        int[] order = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
        for (int i = 9; i > 0; i--) {
            int j = random.nextInt(i + 1), swap = order[i];
            order[i] = order[j];
            order[j] = swap;
        }
        List<SpikeFeature.EndSpike> spikes = new ArrayList<>(10);
        for (int i = 0; i < 10; i++) {
            double angle = i / 10.0 * Mth.TWO_PI + .2;
            int size = order[i];
            spikes.add(new SpikeFeature.EndSpike(Mth.floor(Math.cos(angle) * 140), Mth.floor(Math.sin(angle) * 140),
                    3 + size / 4, 96 + size * 6, size == 1 || size == 2));
        }
        return spikes;
    }
}
