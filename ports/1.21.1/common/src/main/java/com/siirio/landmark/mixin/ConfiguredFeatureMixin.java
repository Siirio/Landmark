package com.siirio.landmark.mixin;

import com.siirio.landmark.Columns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A landmark is its scene and its own plants: no other decoration is placed into it at world generation, neither
 * ores and springs nor what spills over from the biome beside it. Growth in a played world is not touched.
 */
@Mixin(ConfiguredFeature.class)
public abstract class ConfiguredFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void landmark$spareLandmarks(WorldGenLevel level, ChunkGenerator generator, RandomSource random,
                                         BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!(level instanceof WorldGenRegion region)) return;
        String feature = ((ConfiguredFeature<?, ?>) (Object) this).feature().getClass().getName();
        if (!feature.startsWith("com.siirio.landmark.")
                && Columns.landmark(region.getLevel().getChunkSource().randomState(), pos.getX(), pos.getY(), pos.getZ())) {
            cir.setReturnValue(false);
        }
    }
}
