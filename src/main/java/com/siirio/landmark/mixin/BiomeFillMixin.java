package com.siirio.landmark.mixin;

import com.siirio.landmark.LandmarkBiomes;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BiomeFillMixin {
    /** A ModifyArg handler cannot see the method's own parameters, so the random state is noted on entry. */
    @Unique
    private static final ThreadLocal<RandomState> landmark$filling = new ThreadLocal<>();

    @Inject(method = "doCreateBiomes", at = @At("HEAD"))
    private void landmark$noteRandom(Blender blender, RandomState random, StructureManager structures,
                                     ChunkAccess chunk, CallbackInfo ci) {
        landmark$filling.set(random);
    }

    @ModifyArg(method = "doCreateBiomes", index = 0, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/ChunkAccess;fillBiomesFromNoise(Lnet/minecraft/world/level/biome/BiomeResolver;Lnet/minecraft/world/level/biome/Climate$Sampler;)V"))
    private BiomeResolver landmark$landformBiomes(BiomeResolver resolver) {
        return LandmarkBiomes.wrap(resolver, landmark$filling.get());
    }
}
