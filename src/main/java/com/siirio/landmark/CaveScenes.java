package com.siirio.landmark;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The preview's cave landmarks, rare and deep: inside its square a cave is its baked scene block for block. */
final class CaveScenes {
    static final int CELL = 2048;
    /** Cells in a hundred that hold a cave. */
    private static final int OCCUPIED = 35;
    private static final int JITTER = 800;
    /** World y of voxel 0, just above the bedrock layers. */
    private static final int BASE = -59;
    /** Rock left between a cave and the ground above it. */
    private static final int ROOF = 10;
    /** How far outside its square a tunnel or river narrows until it closes. */
    private static final int TAIL = 32;
    private static final int RADIUS = Scene.N / 2;
    private static final Map<Key, Terrain.Site> SITES = new ConcurrentHashMap<>();
    private static final Terrain.Site NONE = new Terrain.Site(null, null, 0, 0, 0);
    private static final Map<String, Integer> HOLLOW = new ConcurrentHashMap<>();

    private record Key(long seed, int x, int z) {
    }

    private CaveScenes() {
    }

    static void clear() {
        SITES.clear();
    }

    /** The cave of a cell, or null. It stands only where the land leaves it room at its full size. */
    static Terrain.Site at(long seed, int cellX, int cellZ, Terrain.Climates climates) {
        Key key = new Key(seed, cellX, cellZ);
        Terrain.Site site = SITES.get(key);
        // not computeIfAbsent: climate sampling is too slow to hold the map's lock
        if (site == null) SITES.put(key, site = place(seed, cellX, cellZ, climates));
        return site == NONE ? null : site;
    }

    private static Terrain.Site place(long seed, int cellX, int cellZ, Terrain.Climates climates) {
        long h = Noise.mix(seed, cellX, cellZ, 61);
        if (Math.floorMod(h, 100L) >= OCCUPIED) return NONE;
        var scenes = Scene.INDEX.cave();
        String id = scenes.get((int) Math.floorMod(h >>> 8, (long) scenes.size()));
        int x = cellX * CELL + CELL / 2 + (int) Math.floorMod(h >>> 20, 2L * JITTER + 1) - JITTER;
        int z = cellZ * CELL + CELL / 2 + (int) Math.floorMod(h >>> 36, 2L * JITTER + 1) - JITTER;
        int top = BASE + hollow(id);
        for (int dx = -RADIUS; dx <= RADIUS; dx += 32) {
            for (int dz = -RADIUS; dz <= RADIUS; dz += 32) {
                Terrain.Climate c = climates.at(x + dx, z + dz);
                if (Land.height(seed, x + dx, z + dz, c) < top + ROOF
                        || Landforms.floor(seed, x + dx, z + dz, climates) < top) return NONE;
            }
        }
        return new Terrain.Site(null, id, x, z, (int) (h >>> 52) & 7);
    }

    /** One past the highest voxel of a scene's hollows: open, with rock over it. */
    private static int hollow(String id) {
        return HOLLOW.computeIfAbsent(id, key -> {
            Scene scene = Scene.get(key);
            byte[] voxel = new byte[Scene.N];
            int top = 0;
            for (int x = 0; x < Scene.N; x++) {
                for (int z = 0; z < Scene.N; z++) {
                    scene.column(x, z, voxel);
                    boolean covered = false;
                    for (int v = Scene.N - 1; v >= top; v--) {
                        if (!open(voxel[v])) covered = true;
                        else if (covered) {
                            top = v + 1;
                            break;
                        }
                    }
                }
            }
            return top;
        });
    }

    /** The nearest cave of that name, or null within 40 cells. */
    static Terrain.Site nearest(long seed, String name, int fromX, int fromZ, Terrain.Climates climates) {
        Terrain.Site found = null;
        double distance = Double.MAX_VALUE;
        for (int ring = 0; ring <= 40 && (ring - 1) * CELL < distance; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int k = -ring; k <= ring; k += Math.abs(i) == ring ? 1 : Math.max(1, 2 * ring)) {
                    Terrain.Site site = at(seed, Math.floorDiv(fromX, CELL) + i, Math.floorDiv(fromZ, CELL) + k, climates);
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

    /** True inside the square and height of a cave's own blocks. */
    static boolean owns(long seed, int x, int y, int z, Terrain.Climates climates) {
        if (y < BASE || y >= BASE + Scene.N) return false;
        Terrain.Site site = at(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), climates);
        if (site == null) return false;
        int sx = (int) site.localX(x, z) + RADIUS, sz = (int) site.localZ(x, z) + RADIUS;
        return sx >= 0 && sz >= 0 && sx < Scene.N && sz < Scene.N && y < BASE + hollow(site.id()) + ROOF;
    }

    static void carve(long seed, Terrain.Column column, int x, int z, Terrain.Climates climates,
                      Terrain.Scratch scratch) {
        Terrain.Site site = at(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), climates);
        if (site == null) return;
        int sx = (int) site.localX(x, z) + RADIUS, sz = (int) site.localZ(x, z) + RADIUS;
        double out = Math.hypot(Math.max(0, Math.max(-sx, sx - (Scene.N - 1))),
                Math.max(0, Math.max(-sz, sz - (Scene.N - 1))));
        if (out >= TAIL) return;
        byte[] voxel = scratch.voxels[0];
        Scene.get(site.id()).column(sx, sz, voxel);
        int minY = Terrain.Dim.OVERWORLD.minY;
        int end = Math.min(Math.min(column.ground - ROOF, column.bottom), BASE + hollow(site.id()) + ROOF);
        if (out == 0) {
            for (int y = BASE; y < end; y++) column.blocks[y - minY] = Landforms.block(voxel[y - BASE]);
            column.caveFrom = BASE;
            column.caveTo = Math.max(BASE, end);
            return;
        }
        // past the square only the openings go on, shrinking to a point
        int shrink = 1 + (int) (out / 3 + 4 * Noise.noise(seed + 62, x / 13.0, z / 13.0) * out / TAIL);
        for (int y = BASE; y < end; y++) {
            int v = y - BASE;
            if (voxel[Math.max(0, v - shrink)] == Terrain.AIR && voxel[v] == Terrain.AIR
                    && voxel[Math.min(Scene.N - 1, v + shrink)] == Terrain.AIR) column.blocks[y - minY] = Terrain.AIR;
        }
    }

    private static boolean open(int material) {
        return material == Terrain.AIR || Terrain.liquid(material);
    }
}
