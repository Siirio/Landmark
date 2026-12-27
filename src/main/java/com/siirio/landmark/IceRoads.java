package com.siirio.landmark;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.InflaterInputStream;

/**
 * The ice roads: long boat race tracks from a summit down to a finish line, baked from the previews in
 * design/ice block for block. At most one of the three stands in each region of cold country; the land around
 * its rectangle rises or falls to meet it.
 */
final class IceRoads {
    static final String BIOME = "ice_roads";
    static final List<String> TRACKS = List.of("ice_roads", "spike_run", "big_drops");
    private static final int WIDTH = 384, LENGTH = 900;
    /** World height of voxel 0: the lowest road then lies just above the sea. */
    private static final int BASE = 46;
    /** How far outside the rectangle the natural land bends to meet it. */
    private static final int MARGIN = 160;
    private static final int REGION = 4096;
    private static final int TRIES = 12;
    private static final double COLD = -.15, INLAND = .05;
    private static final Map<Key, Track> PLACED = new ConcurrentHashMap<>();
    private static final Track NONE = new Track(null, 0, 0);
    private static final Map<String, Blocks> LOADED = new ConcurrentHashMap<>();

    private record Key(long seed, int x, int z) {
    }

    /** A track in its region: which one, and the world position of its corner. */
    record Track(String id, int x, int z) {
        int centreX() {
            return x + WIDTH / 2;
        }

        int centreZ() {
            return z + LENGTH / 2;
        }

        private boolean within(int bx, int bz, int margin) {
            return id != null && bx >= x - margin && bz >= z - margin && bx < x + WIDTH + margin && bz < z + LENGTH + margin;
        }
    }

    /** One baked track: per column the ground height and the (material, length) runs from voxel 0 up. */
    private static final class Blocks {
        final byte[] data;
        final int[] offset = new int[WIDTH * LENGTH];

        Blocks(byte[] data) {
            this.data = data;
            for (int i = 0, p = 0; i < offset.length; i++) {
                offset[i] = p;
                p += 3 + 2 * (data[p + 2] & 255);
            }
        }

        int ground(int x, int z) {
            int p = offset[x + WIDTH * z];
            return (data[p] & 255) | (data[p + 1] & 255) << 8;
        }
    }

    private IceRoads() {
    }

    static void clear() {
        PLACED.clear();
    }

    private static Blocks blocks(String id) {
        return LOADED.computeIfAbsent(id, key -> {
            try (InputStream in = IceRoads.class.getResourceAsStream("/data/landmark/ice/" + key + ".bin")) {
                if (in == null) throw new IllegalStateException("Missing track file " + key);
                return new Blocks(new InflaterInputStream(in).readAllBytes());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private static Track region(long seed, int cellX, int cellZ, Terrain.Climates climates) {
        Key key = new Key(seed, cellX, cellZ);
        Track placed = PLACED.get(key);
        // not computeIfAbsent: climate sampling is too slow to hold the map's lock
        if (placed == null) PLACED.put(key, placed = place(seed, cellX, cellZ, climates));
        return placed;
    }

    /** The first of a few spots where the whole rectangle lies inland in cold country. */
    private static Track place(long seed, int cellX, int cellZ, Terrain.Climates climates) {
        if (!Settings.landmark(BIOME + "_0")) return NONE;
        String id = TRACKS.get((int) Math.floorMod(Noise.mix(seed, cellX, cellZ, 131), (long) TRACKS.size()));
        for (int attempt = 0; attempt < TRIES; attempt++) {
            long h = Noise.mix(seed, cellX, cellZ, 132 + attempt);
            // far enough from the region's edges that no two margins meet
            int x = cellX * REGION + MARGIN + (int) Math.floorMod(h, (long) (REGION - WIDTH - 2 * MARGIN));
            int z = cellZ * REGION + MARGIN + (int) Math.floorMod(h >>> 24, (long) (REGION - LENGTH - 2 * MARGIN));
            if (cold(x, z, climates)) return new Track(id, x, z);
        }
        return NONE;
    }

    private static boolean cold(int x, int z, Terrain.Climates climates) {
        for (int i = 0; i <= 2; i++) {
            for (int k = 0; k <= 4; k++) {
                Terrain.Climate c = climates.at(x + i * WIDTH / 2, z + k * LENGTH / 4);
                if (c.temperature() > COLD || c.continents() < INLAND) return false;
            }
        }
        return true;
    }

    /** The track of the region holding x,z, or null where the region has none. */
    static Track at(long seed, int x, int z, Terrain.Climates climates) {
        Track track = region(seed, Math.floorDiv(x, REGION), Math.floorDiv(z, REGION), climates);
        return track == NONE ? null : track;
    }

    /** True on the track's own rectangle, {@code margin} blocks wider each way. */
    static boolean inside(long seed, int x, int z, int margin, Terrain.Climates climates) {
        Track track = at(seed, x, z, climates);
        return track != null && track.within(x, z, margin);
    }

    /** The lowest world height the track owns at x,z, or MAX_VALUE on other land. */
    static int floor(long seed, int x, int z, Terrain.Climates climates) {
        return inside(seed, x, z, 0, climates) ? BASE : Integer.MAX_VALUE;
    }

    /** Builds the column if a track or the land bending to it is here; false leaves it to the caller. */
    static boolean fill(long seed, Terrain.Column column, int x, int z, Terrain.Climates climates) {
        Track track = at(seed, x, z, climates);
        if (track == null || !track.within(x, z, MARGIN)) return false;
        Blocks blocks = blocks(track.id());
        int lx = x - track.x(), lz = z - track.z();
        int cx = Math.max(0, Math.min(WIDTH - 1, lx)), cz = Math.max(0, Math.min(LENGTH - 1, lz));
        if (lx != cx || lz != cz) {
            Terrain.Climate climate = climates.at(x, z);
            double natural = Land.height(seed, x, z, climate);
            double away = Math.hypot(lx - cx, lz - cz) + (Noise.noise(seed + 133, x / 19.0, z / 19.0) - .5) * 24;
            int height = (int) Math.round(Noise.lerp(BASE + blocks.ground(cx, cz), natural, Noise.step(0, MARGIN, away)));
            Land.fill(seed, column, x, z, climate, height, natural);
            return true;
        }
        int minY = Terrain.Dim.OVERWORLD.minY;
        Terrain.fill(column.blocks, 0, BASE - minY, Terrain.ROCK);
        int p = blocks.offset[lx + WIDTH * lz];
        int count = blocks.data[p + 2] & 255;
        int y = BASE - minY;
        p += 3;
        for (int i = 0; i < count; i++, p += 2) {
            int end = y + (blocks.data[p + 1] & 255);
            Terrain.fill(column.blocks, y, end, blocks.data[p]);
            y = end;
        }
        column.bottom = BASE;
        column.ground = BASE + blocks.ground(lx, lz);
        return true;
    }

    /** The centre of the nearest track of that name, or null within 64 000 blocks. */
    static int[] nearest(long seed, String id, int fromX, int fromZ, Terrain.Climates climates) {
        int[] found = null;
        double distance = Double.MAX_VALUE;
        int homeX = Math.floorDiv(fromX, REGION), homeZ = Math.floorDiv(fromZ, REGION);
        // square rings of regions outwards; a later ring can still hold a nearer one than a corner hit
        for (int ring = 0; ring <= 16 && (ring - 1) * REGION < distance; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int k = -ring; k <= ring; k += Math.abs(i) == ring ? 1 : Math.max(1, 2 * ring)) {
                    Track track = region(seed, homeX + i, homeZ + k, climates);
                    if (track == NONE || id != null && !track.id().equals(id)) continue;
                    double d = Math.hypot(track.centreX() - fromX, track.centreZ() - fromZ);
                    if (d < distance) {
                        distance = d;
                        found = new int[]{track.centreX(), track.centreZ()};
                    }
                }
            }
        }
        return found;
    }
}
