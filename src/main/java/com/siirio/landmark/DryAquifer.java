package com.siirio.landmark;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.jetbrains.annotations.Nullable;

/**
 * Replaces the vanilla aquifer with one comparison: seas and rivers fill with water, land stays dry
 * underground, lava lies at the bottom.
 */
public record DryAquifer(TerrainFunction function, DensityFunction continents, int seaLevel) implements Aquifer {
    @Override
    public @Nullable BlockState computeSubstance(DensityFunction.FunctionContext context, double density) {
        if (density > 0) return null;
        int x = context.blockX(), y = context.blockY(), z = context.blockZ();
        if (function.dim == Terrain.Dim.OVERWORLD) {
            if (y >= seaLevel) return Blocks.AIR.defaultBlockState();
            Terrain.Column column = function.terrain().peek(function.dim, x, z);
            if (column == null) {
                function.compute(context);
                column = function.terrain().peek(function.dim, x, z);
            }
            // a landmark holds exactly its own water, which the surface rule paints
            if (column != null && column.owns(y)) return Blocks.AIR.defaultBlockState();
            if (y < -54) return Blocks.LAVA.defaultBlockState();
            boolean submerged = column != null && column.ground <= seaLevel && y >= column.ground - 6;
            return (submerged ? Blocks.WATER : Blocks.AIR).defaultBlockState();
        }
        if (function.dim == Terrain.Dim.NETHER) {
            // a landmark holds exactly its own lava
            Terrain.Column column = function.terrain().peek(function.dim, x, z);
            if (column == null) {
                function.compute(context);
                column = function.terrain().peek(function.dim, x, z);
            }
            if (column != null && column.weight >= .5f && y < column.blocks.length && column.blocks[y] == 41) {
                return Blocks.LAVA.defaultBlockState();
            }
            if (y < seaLevel && (column == null || !column.owns(y))) return Blocks.LAVA.defaultBlockState();
        }
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    public boolean shouldScheduleFluidUpdate() {
        return false;
    }
}
