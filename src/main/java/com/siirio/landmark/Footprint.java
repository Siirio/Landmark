package com.siirio.landmark;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What of a scene is the landmark itself and what is only the floor it was drawn on. The landmark is placed block
 * for block; its floor gives way to natural ground that runs level beside it and eases into the land, so the
 * scene's square never shows.
 */
final class Footprint {
    /** How far past the square the distances to the landmark are known. */
    static final int MARGIN = 112;
    private static final int SIDE = Scene.N + 2 * MARGIN;
    /** Ground this much above or below the scene's floor is shaped, not floor. */
    private static final int RELIEF = 6;
    /** Things narrower than twice this are objects standing on the ground, such as pillars and walls. */
    private static final int NARROW = 14;
    /** Water with no dry land this near is open sea, which the world already has. */
    private static final int SHORE = 24;
    private static final int BANK = 3;
    private static final boolean[] BUILT = new boolean[128];

    static {
        for (int material : new int[]{16, 17, 18, 19, 34, 35, 36, 37, 38, 39, 40, 44, 61, 77, 78, 82, 91, 96, 97, 98}) BUILT[material] = true;
    }

    private static final Map<String, Footprint> LOADED = new ConcurrentHashMap<>();

    /** Per scene column: first air above the ground. */
    private final short[] top = new short[Scene.N * Scene.N];
    /** The highest water voxel of a column, or -1. */
    private final short[] water = new short[Scene.N * Scene.N];
    /** Blocks to the nearest column of the landmark itself, over the square and its margin; 255 is that or more. */
    private final byte[] distance = new byte[SIDE * SIDE];
    /** Columns holding or lining the scene's own raised water. */
    private final boolean[] bank = new boolean[Scene.N * Scene.N];

    /** True where the landmark stands well inside its square, so none of it has to give way. */
    final boolean compact;
    /** The commonest ground level of the scene. */
    final int floor;

    static Footprint of(String id) {
        return LOADED.computeIfAbsent(id, Footprint::new);
    }

    private Footprint(String id) {
        Scene scene = Scene.get(id);
        int n = Scene.N, area = n * n;
        byte[] voxel = new byte[n];
        boolean[] has = new boolean[area];
        // wood, crowns, caps and bone are never floor, however low a root or a rib ends
        boolean[] built = new boolean[area];
        int[] heights = new int[n + 1];
        int dry = 0;
        for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
                int i = x + n * z;
                has[i] = scene.has(x, z);
                scene.column(x, z, voxel);
                top[i] = (short) Landforms.surface(voxel);
                for (byte material : voxel) built[i] |= BUILT[material & 127];
                water[i] = (short) Landforms.waterTop(voxel);
                if (has[i]) {
                    heights[top[i]]++;
                    if (water[i] < 0) dry++;
                }
            }
        }
        // the floor is the commonest ground level
        int floor = 0;
        for (int h = 0; h <= n; h++) if (heights[h] > heights[floor]) floor = h;
        for (int i = 0; i < area; i++) {
            if (!has[i]) {
                top[i] = (short) floor;
                water[i] = -1;
            }
        }
        this.floor = floor;
        short[] opened = window(window(top, false), true);

        for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
                // water held above or below the sea needs its banks exactly as drawn
                if (water[x + n * z] < 0 || water[x + n * z] == Landforms.SEA_PLANE - 1) continue;
                for (int dz = -BANK; dz <= BANK; dz++) {
                    for (int dx = -BANK; dx <= BANK; dx++) bank[clamp(x + dx) + n * clamp(z + dz)] = true;
                }
            }
        }
        boolean[] land = new boolean[area];
        for (int i = 0; i < area; i++) land[i] = has[i] && water[i] < 0 && top[i] >= Landforms.SEA_PLANE;
        byte[] shore = distances(land, n);

        // a scene opens onto the sea when its water runs along much of the square's edge; a lake does not
        int wet = 0;
        for (int v = 0; v < n; v++) {
            for (int i : new int[]{v, v + n * (n - 1), n * v, n - 1 + n * v}) if (water[i] == Landforms.SEA_PLANE - 1) wet++;
        }
        boolean sea = wet > n / 2;

        boolean[] own = new boolean[SIDE * SIDE];
        for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
                int i = x + n * z;
                if (!has[i]) continue;
                // a narrow thing keeps its foot; broad shape is what runs on past the square
                boolean whole = top[i] - opened[i] <= RELIEF;
                boolean is;
                if (water[i] >= 0) {
                    is = !sea || water[i] != Landforms.SEA_PLANE - 1 || (shore[i] & 255) <= SHORE;
                } else {
                    is = built[i] || Math.abs(top[i] - floor) > RELIEF || !whole;
                }
                own[x + MARGIN + SIDE * (z + MARGIN)] = is;
                            }
        }
        System.arraycopy(distances(own, SIDE), 0, distance, 0, distance.length);
        int outer = 0, taken = 0;
        for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
                if (Math.hypot(x - n / 2.0, z - n / 2.0) < n * .38) continue;
                outer++;
                if (owns(x, z)) taken++;
            }
        }
        compact = taken < outer / 20;
    }

    /** True where the column is the landmark's own; scene coordinates, false outside the square. */
    boolean owns(int x, int z) {
        return x >= 0 && z >= 0 && x < Scene.N && z < Scene.N && distance(x, z) == 0;
    }

    int distance(int x, int z) {
        int i = x + MARGIN, k = z + MARGIN;
        return i < 0 || k < 0 || i >= SIDE || k >= SIDE ? 255 : distance[i + SIDE * k] & 255;
    }

    /** The highest water voxel of a column, or -1. */
    int water(int x, int z) {
        return water[x + Scene.N * z];
    }

    boolean bank(int x, int z) {
        return bank[x + Scene.N * z];
    }

    int top(int x, int z) {
        return top[x + Scene.N * z];
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(Scene.N - 1, v));
    }

    /** The lowest or highest value within {@link #NARROW} of each column, in a round window. */
    private static short[] window(short[] from, boolean max) {
        int n = Scene.N;
        short[] out = new short[n * n];
        for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
                int best = from[x + n * z];
                for (int dz = -NARROW; dz <= NARROW; dz++) {
                    int reach = (int) Math.sqrt(NARROW * NARROW - dz * dz), row = n * clamp(z + dz);
                    for (int dx = -reach; dx <= reach; dx++) {
                        int v = from[clamp(x + dx) + row];
                        if (max ? v > best : v < best) best = v;
                    }
                }
                out[x + n * z] = (short) best;
            }
        }
        return out;
    }

    /** Chamfer distance in blocks to the nearest set cell of a square grid, held at 255. */
    private static byte[] distances(boolean[] set, int side) {
        int[] d = new int[set.length];
        Arrays.fill(d, 1 << 20);
        for (int i = 0; i < set.length; i++) if (set[i]) d[i] = 0;
        for (int pass = 0; pass < 2; pass++) {
            int step = pass == 0 ? 1 : -1;
            for (int k = 0; k < side; k++) {
                int z = pass == 0 ? k : side - 1 - k;
                for (int j = 0; j < side; j++) {
                    int x = pass == 0 ? j : side - 1 - j;
                    int i = x + side * z, best = d[i];
                    boolean row = z - step >= 0 && z - step < side;
                    if (x - step >= 0 && x - step < side) best = Math.min(best, d[i - step] + 3);
                    if (row) {
                        best = Math.min(best, d[i - step * side] + 3);
                        if (x - 1 >= 0) best = Math.min(best, d[i - step * side - 1] + 4);
                        if (x + 1 < side) best = Math.min(best, d[i - step * side + 1] + 4);
                    }
                    d[i] = best;
                }
            }
        }
        byte[] out = new byte[set.length];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Math.min(255, (d[i] + 1) / 3);
        return out;
    }
}
