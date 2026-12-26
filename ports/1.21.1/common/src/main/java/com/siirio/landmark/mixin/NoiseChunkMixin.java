package com.siirio.landmark.mixin;

import com.siirio.landmark.DryAquifer;
import com.siirio.landmark.TerrainFunction;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NoiseChunk.class)
public abstract class NoiseChunkMixin {
    @Shadow
    @Final
    @Mutable
    private Aquifer aquifer;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void landmark$dryAquifer(int cellCountXZ, RandomState random, int minX, int minZ, NoiseSettings noise,
                                     DensityFunctions.BeardifierOrMarker beardifier, NoiseGeneratorSettings settings,
                                     Aquifer.FluidPicker picker, Blender blender, CallbackInfo ci) {
        // the wired router carries the seeded copy of the terrain function
        TerrainFunction function = TerrainFunction.of(random.router());
        if (function != null) {
            aquifer = new DryAquifer(function, random.router().continents(), settings.seaLevel());
        }
    }
}
