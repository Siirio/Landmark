package com.siirio.landmark.mixin;

import com.siirio.landmark.Columns;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BaseHeightMixin {
    @Inject(method = "getBaseHeight", at = @At("HEAD"), cancellable = true)
    private void landmark$columnHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level,
                                       RandomState random, CallbackInfoReturnable<Integer> cir) {
        int seaLevel = ((NoiseBasedChunkGenerator) (Object) this).getSeaLevel();
        Integer height = Columns.height(random, x, z, type, level, seaLevel);
        if (height != null) cir.setReturnValue(height);
    }
}
