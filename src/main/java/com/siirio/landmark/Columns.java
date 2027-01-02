package com.siirio.landmark;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/** Column lookups for code outside the noise step. */
public final class Columns {
    private Columns() {
    }

    public static Terrain.Column column(RandomState random, int x, int z) {
        var router = random.router();
        TerrainFunction function = TerrainFunction.of(router);
        if (function == null) return null;
        return function.terrain().column(function.dim, x, z, function);
    }

    /**
     * The generator's height question answered from the column itself. Vanilla builds a whole noise chunk
     * for every single query, and stream planners and structures ask thousands. Null: not our Overworld.
     */
    public static Integer height(RandomState random, int x, int z, Heightmap.Types type, LevelHeightAccessor level,
                                 int seaLevel) {
        TerrainFunction function = TerrainFunction.of(random.router());
        if (function == null || function.dim != Terrain.Dim.OVERWORLD) return null;
        Terrain.Column column = column(random, x, z);
        int top = Math.min(level.getMaxBuildHeight(), function.dim.minY + function.dim.height) - 1;
        for (int y = top; y >= Math.max(level.getMinBuildHeight(), function.dim.minY); y--) {
            int material = column.blocks[y - function.dim.minY];
            var block = switch (material) {
                case Terrain.AIR -> y < seaLevel && column.ground <= seaLevel && y >= column.ground - 6 && !column.owns(y)
                        ? Blocks.WATER : Blocks.AIR;
                case 8 -> Blocks.WATER;
                case 41 -> Blocks.LAVA;
                default -> Blocks.STONE;
            };
            if (type.isOpaque().test(block.defaultBlockState())) return y + 1;
        }
        return level.getMinBuildHeight();
    }

    /** True where this is our Overworld. */
    public static boolean overworld(RandomState random) {
        TerrainFunction function = TerrainFunction.of(random.router());
        return function != null && function.dim == Terrain.Dim.OVERWORLD;
    }

    /** True on the rectangle of an ice track. */
    public static boolean iceTrack(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        TerrainFunction function = TerrainFunction.of(level.getChunkSource().randomState().router());
        return function != null && function.dim == Terrain.Dim.OVERWORLD
                && IceRoads.inside(function.terrain().seed, pos.getX(), pos.getZ(), 0, function);
    }

    public static int ground(RandomState random, int x, int z) {
        Terrain.Column column = column(random, x, z);
        return column == null ? 0 : column.ground;
    }

    static int floor(RandomState random, int x, int z) {
        Terrain.Column column = column(random, x, z);
        return column == null ? 0 : column.floor;
    }

    /** True where x,y,z belongs to a landmark, so no structure or decoration may overwrite it. */
    public static boolean landmark(RandomState random, int x, int y, int z) {
        TerrainFunction function = TerrainFunction.of(random.router());
        return function != null && function.terrain().owns(function.dim, x, y, z, function);
    }

    /** True where carvers must leave the block: a landmark's own, or anywhere a Nether landmark reaches. */
    public static boolean protects(RandomState random, int x, int y, int z) {
        TerrainFunction function = TerrainFunction.of(random.router());
        if (function == null) return false;
        Terrain.Column column = function.terrain().column(function.dim, x, z, function);
        return function.dim == Terrain.Dim.NETHER ? column.landform > 0 : column.owns(y);
    }
}
