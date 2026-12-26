package com.siirio.landmark.mixin;

import com.siirio.landmark.Columns;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.carver.CarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla carvers come from the biome source's own biomes, so ours cannot switch them off by listing none. The
 * Nether carver overrides the method, hence NetherCarverMixin.
 */
@Mixin(WorldCarver.class)
public abstract class CarverMixin {
    @Inject(method = "carveBlock(Lnet/minecraft/world/level/levelgen/carver/CarvingContext;"
            + "Lnet/minecraft/world/level/levelgen/carver/CarverConfiguration;"
            + "Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/function/Function;"
            + "Lnet/minecraft/world/level/chunk/CarvingMask;Lnet/minecraft/core/BlockPos$MutableBlockPos;"
            + "Lnet/minecraft/core/BlockPos$MutableBlockPos;Lnet/minecraft/world/level/levelgen/Aquifer;"
            + "Lorg/apache/commons/lang3/mutable/MutableBoolean;)Z", at = @At("HEAD"), cancellable = true)
    private void landmark$spareLandforms(CarvingContext context, CarverConfiguration config, ChunkAccess chunk,
                                         Function<BlockPos, Holder<Biome>> biomes, CarvingMask mask,
                                         BlockPos.MutableBlockPos pos, BlockPos.MutableBlockPos below,
                                         Aquifer aquifer, MutableBoolean reachedSurface,
                                         CallbackInfoReturnable<Boolean> cir) {
        if (Columns.protects(context.randomState(), pos.getX(), pos.getY(), pos.getZ())) cir.setReturnValue(false);
    }
}
