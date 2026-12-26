package com.siirio.landmark.mixin;

import com.siirio.landmark.Columns;
import com.siirio.landmark.SiteCheck;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Structure.class)
public abstract class StructureMixin {
    /** How far the land may stand from a floor: less where the structure does not shape the land around itself. */
    private static final int ROUGH = 10, ADAPTED = 16;

    /** A structure whose pieces the land or a landmark would cut into is not started. */
    @Inject(method = "generate", at = @At("RETURN"), cancellable = true)
    private void landmark$checkSite(RegistryAccess registries, ChunkGenerator generator, BiomeSource biomes,
                                    RandomState random, StructureTemplateManager templates, long seed, ChunkPos chunk,
                                    int references, LevelHeightAccessor level, Predicate<Holder<Biome>> valid,
                                    CallbackInfoReturnable<StructureStart> cir) {
        StructureStart start = cir.getReturnValue();
        if (!start.isValid() || Columns.column(random, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()) == null) return;
        Structure self = (Structure) (Object) this;
        GenerationStep.Decoration step = self.step();
        boolean surface = step == GenerationStep.Decoration.SURFACE_STRUCTURES;
        boolean overworld = Columns.overworld(random);
        // Nether and End: fortresses are placed as underground decoration and would cut through a landmark
        if (!overworld && !surface && step != GenerationStep.Decoration.UNDERGROUND_DECORATION) return;

        List<SiteCheck.Part> parts = new ArrayList<>();
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox box = piece.getBoundingBox();
            int base = SiteCheck.ON_GROUND;
            if (piece instanceof PoolElementStructurePiece pool) {
                // roads and the like follow the ground by themselves
                if (pool.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING) continue;
                base = box.minY() + pool.getGroundLevelDelta();
            } else if (!surface) {
                // hand-built underground pieces (mines, strongholds) are where they mean to be
                base = box.minY();
            }
            parts.add(new SiteCheck.Part(box.minX(), box.minZ(), box.maxX(), box.maxZ(), base, box.maxY()));
        }
        int tolerance = self.terrainAdaptation() == TerrainAdjustment.NONE ? ROUGH : ADAPTED;
        SiteCheck.Ground ground = new SiteCheck.Ground() {
            @Override
            public int height(int x, int z) {
                return Columns.ground(random, x, z);
            }

            @Override
            public boolean landmark(int x, int y, int z) {
                return Columns.landmark(random, x, y, z);
            }
        };
        boolean fits = overworld ? SiteCheck.fits(parts, surface, tolerance, ground)
                : parts.stream().noneMatch(part -> ground.landmark((part.minX() + part.maxX()) >> 1, 200,
                        (part.minZ() + part.maxZ()) >> 1) || ground.landmark(part.minX(), 200, part.minZ())
                        || ground.landmark(part.maxX(), 200, part.maxZ()) || ground.landmark(part.minX(), 200, part.maxZ())
                        || ground.landmark(part.maxX(), 200, part.minZ()));
        if (!fits) cir.setReturnValue(StructureStart.INVALID_START);
    }
}
