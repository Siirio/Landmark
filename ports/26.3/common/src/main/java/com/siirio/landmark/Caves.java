package com.siirio.landmark;

/** What is cut out of the column underground. */
final class Caves {

    /** Rock that holds water in; noise caves must not cut it (see cave_keep.json). */
    static final int BANK = 66;
    private static final int WATER = 8;
    private static final int RIVER_LEVEL = 8;

    private Caves() {
    }

    static void carve(long seed, Terrain.Column column, int x, int z, Terrain.Climates climates,
                      Terrain.Scratch scratch) {
        river(seed, column, x, z);
        CaveScenes.carve(seed, column, x, z, climates, scratch);
    }

    /**
     * Winding water tunnels along the contour lines of a warped noise. All share one water level, so no
     * stretch ever stands higher than the next.
     */
    private static void river(long seed, Terrain.Column column, int x, int z) {
        double region = Noise.step(.48, .62, Noise.noise(seed + 11, x / 900.0, z / 900.0));
        if (region <= 0) return;
        // bent gently: a stronger warp folds the channel over itself and leaves islands and pillars in the water
        double wx = x + (Noise.noise(seed + 12, x / 90.0, z / 90.0) - .5) * 34;
        double wz = z + (Noise.noise(seed + 13, x / 90.0, z / 90.0) - .5) * 34;
        // 0 in mid stream, 1 at the water's edge; never pinched to slivers where a stretch ends
        double t = Math.abs(Noise.noise(seed + 14, wx / 260.0, wz / 260.0) - .5) / (.022 * (.7 + .3 * region));
        if (t >= 1.6) return;
        double open = Math.max(0, 1 - t * t);
        int air = 3 + (int) ((3 + 5 * Noise.noise(seed + 15, x / 41.0, z / 41.0)) * open);
        // deep enough to swim from bank to bank
        int deep = 3 + (int) (2 * open);
        // rock enough above that neither the surface nor a sea floor is opened
        if (Math.min(column.ground, column.bottom) < RIVER_LEVEL + air + 14) return;
        byte[] blocks = column.blocks;
        int level = RIVER_LEVEL - Terrain.Dim.OVERWORLD.minY;
        if (t >= 1) {
            Terrain.fill(blocks, level - 8, level, BANK);
            return;
        }
        Terrain.fill(blocks, level - deep - 3, level - deep, BANK);
        Terrain.fill(blocks, level - deep, level, WATER);
        Terrain.fill(blocks, level, level + air, Terrain.AIR);
    }
}
