package com.siirio.landmark.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ten trunk heights around each tree's own; with three crown widths that is 30 shapes per tree. */
@Mixin(TrunkPlacer.class)
public abstract class TrunkPlacerMixin {
    @Inject(method = "getTreeHeight", at = @At("RETURN"), cancellable = true)
    private void landmark$varyHeight(RandomSource random, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Math.max(Math.min(4, cir.getReturnValueI()), cir.getReturnValueI() + random.nextInt(10) - 2));
    }
}
