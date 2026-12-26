package com.siirio.landmark.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FoliagePlacer.class)
public abstract class FoliagePlacerMixin {
    @Inject(method = "foliageRadius", at = @At("RETURN"), cancellable = true)
    private void landmark$varyRadius(RandomSource random, int trunkHeight, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Math.max(Math.min(2, cir.getReturnValueI()), cir.getReturnValueI() + random.nextInt(3) - 1));
    }
}
