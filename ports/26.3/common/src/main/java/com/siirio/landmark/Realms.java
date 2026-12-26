package com.siirio.landmark;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the Nether and End landmarks stand: rare cells with vanilla terrain between them. Inside its square a
 * landmark is its baked scene block for block; outside, a column carries how much of it is landmark
 * ({@code weight}) and the edge's density, and the noise settings mix that with vanilla's.
 */
final class Realms {
    static final int NETHER_CELL = 1024, END_CELL = 1280;
    private static final int NETHER_JITTER = 224, END_JITTER = 300;
    /** How far outside its square a Nether landmark's edge melts into vanilla's land. */
    private static final int NETHER_MELT = 96;
    /** The preview's lava sea ends with voxel 32; vanilla's highest lava block is 31. */
    private static final int NETHER_OFFSET = -1;
    /** End scenes have nothing to cut at their bottom; this sets their islands at vanilla's height. */
    private static final int END_OFFSET = 16;
    /** How far outside its square an island that reaches the edge thins out. */
    private static final int END_TAIL = 48;
    private static final int HALF = Scene.N / 2;
    /** The sunken arena stays twice the preview's size, for the dragon fight built around it. */
    private static final int ARENA_HALF = Scene.N;
    private static final float[] ARENA = Terrain.heights(Terrain.Dim.END, y -> y < 48 ? 48 - (48 - y) * 1.8 : y);
    private static final Map<String, Integer> ROOF = new ConcurrentHashMap<>();

    private Realms() {
    }

    static boolean inNether(long seed, int x, int z) {
        Terrain.Site site = nether(seed, Math.floorDiv(x, NETHER_CELL), Math.floorDiv(z, NETHER_CELL));
        return site != null && outside(site, x, z) == 0;
    }

    /** Not the arena: the dragon fight places its own things there. */
    static boolean inEnd(long seed, int x, int z) {
        Terrain.Site site = end(seed, endCell(x), endCell(z));
        return site != null && !site.id().equals(Scene.INDEX.arena()) && outside(site, x, z) == 0;
    }

    /** How far x,z lies outside the scene's square, 0 within it. */
    private static double outside(Terrain.Site site, int x, int z) {
        int sx = (int) site.localX(x, z) + HALF, sz = (int) site.localZ(x, z) + HALF;
        return Math.hypot(Math.max(0, Math.max(-sx, sx - (Scene.N - 1))), Math.max(0, Math.max(-sz, sz - (Scene.N - 1))));
    }

    /**
     * The scene column at x,z one voxel per block, the nearest edge column outside the square. {@code occupancy}
     * receives 1 where solid, {@code material} the block there.
     */
    private static void read(Terrain.Site site, long seed, int x, int z, int offset, double out, int height,
                             Terrain.Scratch scratch) {
        // the edge wanders as it runs outwards, so it is not drawn into straight ribs
        double wander = out == 0 ? 0 : (Noise.noise(seed + 41, x / 23.0, z / 23.0) - .5) * Math.min(out, 24) * 1.6;
        byte[] voxel = scratch.voxels[0];
        Scene.get(site.id()).column((int) site.localX(x, z) + HALF + (int) wander,
                (int) site.localZ(x, z) + HALF + (int) wander, voxel);
        for (int y = 0; y < height; y++) {
            int v = y - offset;
            byte m = v >= 0 && v < Scene.N ? Landforms.block(voxel[v]) : 0;
            scratch.material[y] = m;
            scratch.occupancy[y] = m != Terrain.AIR && !Terrain.liquid(m) ? 1 : 0;
        }
    }

    private static boolean empty(long seed, int cellX, int cellZ) {
        return (Noise.mix(seed, cellX, cellZ, 5) & 1) == 0;
    }

    /** The landmark of a Nether cell, or null where vanilla is left alone. */
    static Terrain.Site nether(long seed, int cellX, int cellZ) {
        return empty(seed, cellX, cellZ) ? null
                : site(seed, cellX, cellZ, NETHER_CELL, NETHER_CELL / 2, NETHER_JITTER, Scene.INDEX.nether(), 3);
    }

    /** The landmark of an End cell; the arena holds the centre and nothing else comes within 1000 blocks. */
    static Terrain.Site end(long seed, int cellX, int cellZ) {
        if (cellX == 0 && cellZ == 0) return new Terrain.Site(null, Scene.INDEX.arena(), 0, 0, 0);
        if (empty(seed, cellX, cellZ)) return null;
        Terrain.Site site = site(seed, cellX, cellZ, END_CELL, 0, END_JITTER, Scene.INDEX.end(), 4);
        return Math.hypot(site.centreX(), site.centreZ()) < 1000 ? null : site;
    }

    /** The nearest landmark of that name in the Nether or End, or null within 100 cells. */
    static Terrain.Site nearest(long seed, Terrain.Dim dim, String name, int fromX, int fromZ) {
        boolean nether = dim == Terrain.Dim.NETHER;
        int cell = nether ? NETHER_CELL : END_CELL;
        int homeX = nether ? Math.floorDiv(fromX, cell) : endCell(fromX);
        int homeZ = nether ? Math.floorDiv(fromZ, cell) : endCell(fromZ);
        Terrain.Site found = null;
        double distance = Double.MAX_VALUE;
        for (int ring = 0; ring <= 100 && (ring - 1) * cell < distance; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int k = -ring; k <= ring; k += Math.abs(i) == ring ? 1 : Math.max(1, 2 * ring)) {
                    Terrain.Site site = nether ? nether(seed, homeX + i, homeZ + k) : end(seed, homeX + i, homeZ + k);
                    if (site == null || !LandmarkBiomes.landmarkName(site.id()).equals(name)) continue;
                    double d = Math.hypot(site.centreX() - fromX, site.centreZ() - fromZ);
                    if (d < distance) {
                        distance = d;
                        found = site;
                    }
                }
            }
        }
        return found;
    }

    /** End cells are centred on multiples of the cell size. */
    static int endCell(int block) {
        return Math.floorDiv(block + END_CELL / 2, END_CELL);
    }

    private static Terrain.Site site(long seed, int cellX, int cellZ, int size, int shift, int jitter,
                                     List<String> scenes, int salt) {
        long h = Noise.mix(seed, cellX, cellZ, salt);
        String id = scenes.get((int) Math.floorMod(h, (long) scenes.size()));
        int x = cellX * size + shift + (int) Math.floorMod(h >>> 16, 2L * jitter + 1) - jitter;
        int z = cellZ * size + shift + (int) Math.floorMod(h >>> 32, 2L * jitter + 1) - jitter;
        return new Terrain.Site(null, id, x, z, (int) (h >>> 52) & 7);
    }

    static void fillNether(long seed, Terrain.Column column, int x, int z, Terrain.Scratch scratch) {
        column.weight = 0;
        column.ground = 0;
        Terrain.Site site = nether(seed, Math.floorDiv(x, NETHER_CELL), Math.floorDiv(z, NETHER_CELL));
        if (site == null) return;
        double out = outside(site, x, z);
        double weight = out == 0 ? 1 : 1 - Noise.step(0, NETHER_MELT,
                out + (Noise.noise(seed, x / 37.0, z / 37.0) - .5) * Math.min(out, NETHER_MELT - out));
        if (out >= NETHER_MELT || weight <= 0) return;
        if (out == 0) column.bottom = 0;
        read(site, seed, x, z, NETHER_OFFSET, out, Terrain.Dim.NETHER.height, scratch);
        roof(seed, x, z, scratch, ROOF.computeIfAbsent(site.id(), id -> top(Scene.get(id))) + NETHER_OFFSET);
        write(column, scratch.occupancy, scratch.material, weight);
    }

    /**
     * Above the scene there is rock. A column whose own roof is intact continues into it; where the scene was open
     * to the sky, the air ends under an uneven ceiling instead of a flat one. Nothing of the scene is replaced.
     */
    private static void roof(long seed, int x, int z, Terrain.Scratch scratch, int top) {
        int height = Terrain.Dim.NETHER.height;
        int from = Math.max(0, Math.min(height, top));
        if (from < height && scratch.occupancy[from - 1] < .5f) {
            from = Math.min(height - 8, top + 8 + (int) (40 * Noise.noise(seed + 51, x / 29.0, z / 29.0)
                    + 12 * Noise.noise(seed + 52, x / 7.0, z / 7.0)));
        }
        for (int y = Math.max(0, from); y < height; y++) {
            scratch.occupancy[y] = 1;
            scratch.material[y] = 0;
        }
    }

    /** The highest solid voxel anywhere in the scene. */
    private static int top(Scene scene) {
        byte[] voxel = new byte[Scene.N];
        int top = 0;
        for (int x = 0; x < Scene.N; x++) {
            for (int z = 0; z < Scene.N; z++) {
                scene.column(x, z, voxel);
                for (int y = Scene.N - 1; y > top; y--) {
                    if (voxel[y] != 0 && !Terrain.liquid(voxel[y])) top = y;
                }
            }
        }
        return top + 1;
    }

    static void fillEnd(long seed, Terrain.Column column, int x, int z, Terrain.Scratch scratch) {
        column.weight = 0;
        column.ground = 0;
        Terrain.Site site = end(seed, endCell(x), endCell(z));
        if (site == null) return;
        if (site.id().equals(Scene.INDEX.arena())) {
            arena(seed, column, site, x, z, scratch);
            return;
        }
        double out = outside(site, x, z);
        // vanilla's own islands fade out towards the landmark
        double weight = out == 0 ? 1 : 1 - Noise.step(HALF, END_JITTER,
                Math.max(Math.abs(x - site.centreX()), Math.abs(z - site.centreZ())));
        if (weight <= 0) return;
        float[] occupancy = scratch.occupancy;
        if (out >= END_TAIL) {
            java.util.Arrays.fill(occupancy, 0, Terrain.Dim.END.height, 0);
            java.util.Arrays.fill(scratch.material, (byte) 0);
        } else {
            read(site, seed, x, z, END_OFFSET, out, Terrain.Dim.END.height, scratch);
            if (out > 0) taper(occupancy, 1 - (out + 16 * Noise.noise(seed + 53, x / 23.0, z / 23.0)) / END_TAIL);
        }
        if (out == 0) column.bottom = 0;
        write(column, occupancy, scratch.material, weight);
    }

    private static void arena(long seed, Terrain.Column column, Terrain.Site site, int x, int z, Terrain.Scratch scratch) {
        int out = Math.max(Math.abs(x - site.centreX()), Math.abs(z - site.centreZ()));
        double weight = 1 - Noise.step(ARENA_HALF, END_JITTER, out);
        if (weight <= 0) return;
        float[] occupancy = scratch.occupancy;
        if (out >= ARENA_HALF) {
            java.util.Arrays.fill(occupancy, 0, Terrain.Dim.END.height, 0);
            java.util.Arrays.fill(scratch.material, (byte) 0);
        } else {
            // the arena sits so the vanilla spawn platform at (100, 49, 0) lands just above the crater slope
            Terrain.sample(Scene.get(site.id()), (site.localX(x, z) + ARENA_HALF) / 2 - .5,
                    (site.localZ(x, z) + ARENA_HALF) / 2 - .5, -88, ARENA, 0, Terrain.Dim.END.height, occupancy,
                    scratch.material, scratch);
            taper(occupancy, (ARENA_HALF - out - 28 * Noise.noise(seed + 53, x / 23.0, z / 23.0)) / 48);
        }
        write(column, occupancy, scratch.material, weight);
    }

    /**
     * Every solid run keeps only its upper {@code keep} share, so an island reaching a scene's edge thins out from
     * below instead of ending in a straight face.
     */
    private static void taper(float[] occupancy, double keep) {
        if (keep >= 1) return;
        int height = Terrain.Dim.END.height;
        for (int from = 0; from < height; from++) {
            if (occupancy[from] < .5f) continue;
            int to = from;
            while (to < height && occupancy[to] >= .5f) to++;
            int cut = to - (int) Math.round((to - from) * Math.max(0, keep));
            for (int y = from; y < cut; y++) occupancy[y] = 0;
            from = to;
        }
    }

    private static void write(Terrain.Column column, float[] occupancy, byte[] material, double weight) {
        column.weight = (float) weight;
        // carvers stay out of a landmark
        column.landform = column.weight;
        int height = column.solid.length;
        for (int y = 0; y < height; y++) {
            int m = material[y];
            column.solid[y] = (occupancy[y] - .5f) * .5f;
            column.blocks[y] = (byte) (occupancy[y] >= .5f ? (m == 0 || Terrain.liquid(m) ? Terrain.ROCK : m)
                    : Terrain.liquid(m) ? m : Terrain.AIR);
        }
        int ground = 0;
        while (ground < height && column.blocks[ground] != Terrain.AIR && !Terrain.liquid(column.blocks[ground])) ground++;
        column.ground = ground;
    }
}
