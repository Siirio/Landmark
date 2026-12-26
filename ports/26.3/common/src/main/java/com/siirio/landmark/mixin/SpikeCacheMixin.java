package com.siirio.landmark.mixin;

import com.siirio.landmark.Arena;
import java.util.List;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.level.levelgen.feature.SpikeFeature$SpikeCacheLoader")
public abstract class SpikeCacheMixin {
    @Inject(method = "load(Ljava/lang/Long;)Ljava/util/List;", at = @At("HEAD"), cancellable = true)
    private void landmark$rimSpikes(Long key, CallbackInfoReturnable<List<SpikeFeature.EndSpike>> cir) {
        cir.setReturnValue(Arena.spikes(key));
    }
}
