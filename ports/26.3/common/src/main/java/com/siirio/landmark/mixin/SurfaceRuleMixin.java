package com.siirio.landmark.mixin;

import com.siirio.landmark.TerrainSurface;
import net.minecraft.core.Registry;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TerraBlender swaps the noise settings' surface rule for one per biome namespace, which drops ours from every
 * vanilla and modded biome in the Overworld and Nether. Ours is put back in front of whatever it hands over.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class SurfaceRuleMixin {
    @Unique
    private static final ThreadLocal<RandomState> landmark$painting = new ThreadLocal<>();

    @Inject(method = "buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/blending/Blender;)V",
            at = @At("HEAD"))
    private void landmark$noteRandom(ChunkAccess chunk, WorldGenerationContext context, RandomState random,
                                     StructureManager structures, BiomeManager biomes, Registry<Biome> registry,
                                     Blender blender, CallbackInfo ci) {
        landmark$painting.set(random);
    }

    @ModifyArg(method = "buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/blending/Blender;)V",
            index = 7, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/SurfaceSystem;buildSurface(Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/core/Registry;ZLnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/NoiseChunk;Lnet/minecraft/world/level/levelgen/SurfaceRules$RuleSource;)V"))
    private SurfaceRules.RuleSource landmark$ourRuleFirst(SurfaceRules.RuleSource rules) {
        return TerrainSurface.before(landmark$painting.get(), rules);
    }
}
