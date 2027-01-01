package com.siirio.landmark.mixin;

import com.siirio.landmark.EndArena;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SpikeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpikeFeature.class)
public abstract class SpikeFeatureMixin {
    @Inject(method = "placeSpike", at = @At("HEAD"), cancellable = true)
    private void landmark$fadingTower(ServerLevelAccessor level, RandomSource random, SpikeConfiguration config,
                                      SpikeFeature.EndSpike spike, CallbackInfo ci) {
        if (EndArena.placeTower(level, random, config, spike.getCenterX(), spike.getCenterZ())) ci.cancel();
    }
}
