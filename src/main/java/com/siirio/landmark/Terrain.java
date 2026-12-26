package com.siirio.landmark;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The whole world as a function of (seed, x, z): one column of preview materials per block column.
 * Pure and deterministic, so vanilla, DH and LOD workers get the same answer on any thread.
 */
public final class Terrain {
    public static final int AIR = 0, ROCK = 1;
    static final int SEA = 63;
    private static final Map<Long, Terrain> WORLDS = new ConcurrentHashMap<>();
    public enum Dim {
        OVERWORLD(-64, 512), NETHER(0, 384), END(0, 384);

        public final int minY, height;

        Dim(int minY, int height) {
            this.minY = minY;
            this.height = height;
        }
    }

    /** Climate values at a column; only the Overworld uses them. */
    public record Climate(double continents, double erosion, double ridges, double offset, double factor,
                          double jaggedness, double temperature, double humidity) {
        public static final Climate NONE = new Climate(0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Climate anywhere, for decisions taken at a place other than the column, such as a landform's centre. */
    public interface Climates {
        Climate at(int x, int z);
    }

    public static final class Column {
        /** Material per block, index 0 = dimension min y. */
        public final byte[] blocks = new byte[512];
        /** Nether and End only: the landmark's density per block and its share against vanilla's, 0 to 1. */
        final float[] solid = new float[384];
        float weight;
        /** First air block above the unbroken ground, ignoring caves. */
        public int ground;
        /** First air above the ground that reaches down to the bottom: under arches and domes it stays low. */
        public int floor;
        /** Nether and End: how much of this column is landmark; carvers stay out of it. */
        public float landform;
        /** The lowest height a landmark's own blocks start at, or MAX_VALUE on natural land. */
        int bottom;
        /** The blocks from caveFrom up to caveTo are a cave landmark's own. */
        int caveFrom, caveTo;
        long seed;
        int x, z;
        Dim dim;

        /** True where the block is a landmark's own: nothing else may carve, flood or fill it. */
        boolean owns(int y) {
            return y >= bottom || y >= caveFrom && y < caveTo;
        }
    }

    /** A placed landform or cave: scene, centre and one of eight orientations. */
    public record Site(Scene scene, String id, int centreX, int centreZ, int turn) {
        double localX(int x, int z) {
            return local(x - centreX, z - centreZ, true);
        }

        double localZ(int x, int z) {
            return local(x - centreX, z - centreZ, false);
        }

        private double local(int dx, int dz, boolean first) {
            if ((turn & 4) != 0) dx = -dx;
            return switch (turn & 3) {
                case 0 -> first ? dx : dz;
                case 1 -> first ? dz : -dx;
                case 2 -> first ? -dx : -dz;
                default -> first ? -dz : dx;
            };
        }
    }

    static final class Scratch {
        final Column[] columns = new Column[256];
        final byte[][] voxels = new byte[4][Scene.N];
        final float[] level = new float[Scene.N], occupancy = new float[512];
        final byte[] material = new byte[512];
    }

    static float[] heights(Dim dim, java.util.function.DoubleUnaryOperator source) {
        float[] out = new float[dim.height];
        for (int i = 0; i < out.length; i++) out[i] = (float) source.applyAsDouble(i + dim.minY);
        return out;
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    final long seed;

    private Terrain(long seed) {
        this.seed = seed;
    }

    public static Terrain of(long seed) {
        return WORLDS.computeIfAbsent(seed, Terrain::new);
    }

    public static void clear() {
        WORLDS.clear();
        Landforms.clear();
        CaveScenes.clear();
    }

    /** Memo of the last chunk's columns on this thread: noise fill and surface rules ask for the same ones. */
    public Column column(Dim dim, int x, int z, Climates climates) {
        Scratch scratch = SCRATCH.get();
        int slot = (x & 15) | (z & 15) << 4;
        Column column = scratch.columns[slot];
        if (column == null) column = scratch.columns[slot] = new Column();
        else if (column.x == x && column.z == z && column.seed == seed && column.dim == dim) return column;
        Arrays.fill(column.blocks, (byte) AIR);
        column.landform = 0;
        column.bottom = Integer.MAX_VALUE;
        column.caveFrom = column.caveTo = 0;
        switch (dim) {
            case OVERWORLD -> {
                Landforms.fill(seed, column, x, z, climates, scratch);
                column.floor = groundOf(column.blocks, 0) + dim.minY;
                Caves.carve(seed, column, x, z, climates, scratch);
            }
            case NETHER -> Realms.fillNether(seed, column, x, z, scratch);
            case END -> Realms.fillEnd(seed, column, x, z, scratch);
        }
        if (dim != Dim.OVERWORLD) column.floor = column.ground;
        column.x = x;
        column.z = z;
        column.seed = seed;
        column.dim = dim;
        return column;
    }

    /** The column this thread computed last for x,z, or null. */
    public Column peek(Dim dim, int x, int z) {
        Column column = SCRATCH.get().columns[(x & 15) | (z & 15) << 4];
        return column != null && column.x == x && column.z == z && column.seed == seed && column.dim == dim ? column : null;
    }

    /** True where x,y,z belongs to a landmark, asked without building the column. */
    boolean owns(Dim dim, int x, int y, int z, Climates climates) {
        return switch (dim) {
            case OVERWORLD -> y >= Landforms.floor(seed, x, z, climates) || CaveScenes.owns(seed, x, y, z, climates);
            case NETHER -> Realms.inNether(seed, x, z);
            case END -> Realms.inEnd(seed, x, z);
        };
    }

    static int floor(int value, int size) {
        return Math.floorDiv(value, size);
    }

    Site site(int cellX, int cellZ, int size, int shift, int jitter, java.util.List<String> scenes, int salt) {
        long h = Noise.mix(seed, cellX, cellZ, salt);
        String id = scenes.get((int) Math.floorMod(h, (long) scenes.size()));
        int centreX = cellX * size + shift + (int) Math.floorMod(h >>> 16, 2L * jitter + 1) - jitter;
        int centreZ = cellZ * size + shift + (int) Math.floorMod(h >>> 32, 2L * jitter + 1) - jitter;
        return new Site(null, id, centreX, centreZ, (int) (h >>> 52) & 7);
    }

    private static int groundOf(byte[] blocks, int from) {
        int i = from;
        while (i < blocks.length && blocks[i] != AIR && !liquid(blocks[i])) i++;
        return i;
    }

    static void fill(byte[] blocks, int from, int to, int material) {
        Arrays.fill(blocks, Math.max(0, from), Math.max(0, Math.min(blocks.length, to)), (byte) material);
    }

    static boolean liquid(int material) {
        return material == 8 || material == 41;
    }

    /**
     * Upsamples four voxel columns (1 voxel = 2 blocks) into blocks y in [from, to).
     * occupancy receives the solid share, material the nearest voxel's material.
     */
    static void sample(Scene scene, double voxelX, double voxelZ, int yOffset, float[] source, int from, int to,
                               float[] occupancy, byte[] material, Scratch scratch) {
        int x0 = (int) Math.floor(voxelX), z0 = (int) Math.floor(voxelZ);
        float u = (float) (voxelX - x0), v = (float) (voxelZ - z0);
        for (int i = 0; i < 4; i++) scene.column(x0 + (i & 1), z0 + (i >> 1), scratch.voxels[i]);
        float[] weight = {(1 - u) * (1 - v), u * (1 - v), (1 - u) * v, u * v};
        int near = (u < .5f ? 0 : 1) + (v < .5f ? 0 : 2);
        float[] level = scratch.level;
        Arrays.fill(level, 0);
        for (int i = 0; i < 4; i++) {
            byte[] column = scratch.voxels[i];
            for (int y = 0; y < Scene.N; y++) if (column[y] != 0 && !liquid(column[y])) level[y] += weight[i];
        }
        for (int i = from; i < to; i++) {
            double fy = (source[i] - yOffset) / 2.0 - .25;
            int y0 = Math.max(0, Math.min(Scene.N - 1, (int) Math.floor(fy)));
            int y1 = Math.min(Scene.N - 1, y0 + 1);
            float t = (float) Math.max(0, Math.min(1, fy - y0));
            occupancy[i] = fy >= Scene.N - 1 ? 0 : level[y0] + (level[y1] - level[y0]) * t;
            int nearest = t < .5f ? y0 : y1;
            int m = scratch.voxels[near][nearest];
            for (int k = 0; m == 0 && k < 8; k++) m = scratch.voxels[k & 3][k < 4 ? y0 : y1];
            material[i] = (byte) m;
        }
    }
}
