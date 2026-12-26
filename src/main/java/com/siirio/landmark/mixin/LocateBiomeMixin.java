package com.siirio.landmark.mixin;

import com.mojang.datafixers.util.Pair;
import com.siirio.landmark.LandmarkBiomes;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class LocateBiomeMixin {
    @Inject(method = "findClosestBiome3d", at = @At("RETURN"), cancellable = true)
    private void landmark$landformBiomes(Predicate<Holder<Biome>> wanted, BlockPos from, int radius,
                                         int horizontalStep, int verticalStep,
                                         CallbackInfoReturnable<Pair<BlockPos, Holder<Biome>>> cir) {
        cir.setReturnValue(LandmarkBiomes.nearest((ServerLevel) (Object) this, wanted, from, radius,
                cir.getReturnValue()));
    }
}
