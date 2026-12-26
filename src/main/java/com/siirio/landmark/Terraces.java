package com.siirio.landmark;

/**
 * Two kinds of natural country laid over the land: travertine pools stepping down long stretches of warm coast, and
 * warrens, broken country of long knolls bored through by round stone-lined holes. Pure functions of seed and place.
 */
final class Terraces {
    private static final int STONE = 3, CALCITE = 22, GRASS = 70, WATER = 8;
    /** Height of one pool step, and how many steps climb from the sea. */
    private static final int TIER = 3, TIERS = 4;
    private static final int POOL = 13;
    private static final int KNOLL = 44;
    /** How near the sea a travertine slope lies: the pools run as a long ribbon, never across a whole plain. */
    private static final int REACH = 34;

    private Terraces() {
    }

    /** Cheap test of whether either country can reach x,z at all, so elsewhere nothing more is worked out. */
    static boolean region(long seed, int x, int z) {
        return Noise.noise(seed + 81, x / 650.0, z / 650.0) > .58 || Noise.noise(seed + 82, x / 480.0, z / 480.0) > .66
                || Stones.region(seed, x, z);
    }

    /** True where the coast is travertine; {@code base} is the land's height before it. */
    static boolean travertine(long seed, int x, int z, Terrain.Climate climate, double base) {
        return Settings.biome("travertine_coast") && base >= Terrain.SEA - 2 && base < Terrain.SEA + TIER * TIERS && climate.temperature() > -.1
                && climate.continents() < .07 && climate.continents() > -.2 && Land.river(climate) > .05
                && Noise.noise(seed + 81, x / 650.0, z / 650.0) > .58 && waterside(seed, x, z, climate);
    }

    private static boolean waterside(long seed, int x, int z, Terrain.Climate climate) {
        // the edge of the ribbon wanders, so it does not copy the shore line
        int reach = REACH + (int) ((Noise.noise(seed + 92, x / 47.0, z / 47.0) - .5) * 24);
        for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
            int far = side[0] != 0 && side[1] != 0 ? reach * 7 / 10 : reach;
            if (Land.base(seed, x + side[0] * far, z + side[1] * far, climate) < Terrain.SEA - 1) return true;
        }
        return false;
    }

    /** How fully a warren stands here, 0..1. */
    static double warren(long seed, int x, int z, Terrain.Climate climate, double base) {
        double region = Noise.noise(seed + 82, x / 480.0, z / 480.0);
        if (!Settings.biome("exposed_rabbit_holes") || region <= .63 || base < Terrain.SEA + 2 || climate.temperature() < -.25 || climate.temperature() > .55) return 0;
        return Noise.step(.63, .69, region) * Noise.step(.03, .1, climate.continents())
                * Noise.step(-.25, -.05, climate.erosion()) * Noise.step(.08, .14, Land.river(climate))
                * (1 - Noise.step(95, 115, base));
    }

    /** The land's height with pools and knolls laid on {@code base}. */
    static double height(long seed, int x, int z, Terrain.Climate climate, double base) {
        if (travertine(seed, x, z, climate, base)) {
            int level = level(base);
            return pool(seed, x, z, climate, level) ? level : level + 1;
        }
        double field = Stones.share(seed, x, z, climate, base);
        if (field > 0) return Noise.lerp(base, Stones.level(seed, x, z), field);
        double share = warren(seed, x, z, climate, base);
        return share <= 0 ? base : base + share * rise(seed, x, z);
    }

    /** The block of the pool surface on a step: the lowest lies at sea level. */
    private static int level(double base) {
        return Terrain.SEA - 1 + TIER * Math.max(0, Math.min(TIERS - 1, (int) Math.floor((base - Terrain.SEA + 1) / TIER)));
    }

    /** The pool holding x,z: the hash of the nearest pool point, so pools tile the slope with no land between. */
    private static long cell(long seed, int x, int z) {
        double wx = x + (Noise.noise(seed + 83, x / 9.0, z / 9.0) - .5) * 5, wz = z + (Noise.noise(seed + 84, x / 9.0, z / 9.0) - .5) * 5;
        int cellX = (int) Math.floor(wx / POOL), cellZ = (int) Math.floor(wz / POOL);
        double best = Double.MAX_VALUE;
        long found = 0;
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int k = cellZ - 1; k <= cellZ + 1; k++) {
                long h = Noise.mix(seed, i, k, 85) >>> 1;
                double dx = wx - (i + .2 + .6 * (h & 255) / 255.0) * POOL;
                double dz = wz - (k + .2 + .6 * (h >>> 16 & 255) / 255.0) * POOL;
                if (dx * dx + dz * dz < best) {
                    best = dx * dx + dz * dz;
                    found = h;
                }
            }
        }
        return found;
    }

    /** True where water lies: nothing lower beside it, and of two pools of one step only one side raises the wall. */
    private static boolean pool(long seed, int x, int z, Terrain.Climate climate, int level) {
        long own = cell(seed, x, z);
        for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            double base = Land.base(seed, x + side[0], z + side[1], climate);
            if (base < Terrain.SEA - 2) return false;
            int beside = level(base);
            if (beside < level) return false;
            if (beside == level && cell(seed, x + side[0], z + side[1]) < own) return false;
        }
        return true;
    }

    /** Paints a travertine column: a calcite wall, or two blocks of water over a calcite floor. */
    static void paintPool(long seed, Terrain.Column column, int x, int z, Terrain.Climate climate, int ground, double base) {
        int minY = Terrain.Dim.OVERWORLD.minY, level = level(base);
        Terrain.fill(column.blocks, ground - 4 - TIER - minY, ground - minY, CALCITE);
        // a pool's ground is its water line; the water lies in it and in the block below
        if (ground == level) Terrain.fill(column.blocks, level - 1 - minY, level + 1 - minY, WATER);
    }

    /** One knoll in each square: centre, direction of its length, half sizes, height and the hole through it. */
    private record Knoll(double x, double z, double cos, double sin, double length, double width, double top,
                         double at, double radius, int step) {
        static Knoll of(long seed, int i, int k) {
            long h = Noise.mix(seed, i, k, 86), g = Noise.mix(seed, i, k, 87);
            double angle = (h & 1023) / 1023.0 * Math.PI;
            // mostly small and middling hills, about one in ten large; the hole is sized by its hill
            long roll = (g >>> 32 & 0xFFFF) % 100;
            int size = roll < 45 ? 0 : roll < 90 ? 1 : 2;
            double length = new int[]{5, 8, 12}[size] + (h >>> 10 & 255) / 255.0 * new int[]{3, 4, 4}[size];
            double width = new int[]{4, 6, 8}[size] + (h >>> 18 & 255) / 255.0 * new int[]{2, 2, 3}[size];
            double top = new int[]{4, 7, 11}[size] + (h >>> 26 & 255) / 255.0 * new int[]{2, 3, 4}[size];
            int step = size > 0 && (h >>> 34 & 7) > 4 ? (int) (h >>> 37 & 3) + 1 : 0;
            // the rock over and beside the mouth stays thick, so a bored hill never becomes a shell
            double wished = top * (.22 + .1 * (g & 255) / 255.0), room = Math.min((top - step - 2) / 1.75, length * .4);
            double radius = (g >>> 24 & 7) < 6 ? Math.min(wished, room) : 0;
            return new Knoll((i + .2 + .6 * (h >>> 40 & 255) / 255.0) * KNOLL, (k + .2 + .6 * (h >>> 48 & 255) / 255.0) * KNOLL,
                    Math.cos(angle), Math.sin(angle), length, width, top, ((g >>> 8 & 255) / 255.0 - .5) * length * .6,
                    radius >= 1.4 ? radius : 0, step);
        }
    }

    private static double rise(long seed, int x, int z) {
        double wx = x + (Noise.noise(seed + 88, x / 14.0, z / 14.0) - .5) * 7, wz = z + (Noise.noise(seed + 89, x / 14.0, z / 14.0) - .5) * 7;
        int cellX = Math.floorDiv(x, KNOLL), cellZ = Math.floorDiv(z, KNOLL);
        double rise = 0;
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int k = cellZ - 1; k <= cellZ + 1; k++) {
                Knoll n = Knoll.of(seed, i, k);
                double u = ((wx - n.x) * n.cos + (wz - n.z) * n.sin) / n.length;
                double v = (-(wx - n.x) * n.sin + (wz - n.z) * n.cos) / n.width;
                if (Math.abs(u) > 1.6 || Math.abs(v) > 1.6) continue;
                rise = Math.max(rise, n.top * Math.exp(-(u * u * u * u + v * v * v * v)));
            }
        }
        return rise + (Noise.noise(seed + 90, x / 6.0, z / 6.0) - .5) * 2.4;
    }

    /** Bores the holes through a warren column: a stone collar, then the air, over a grass floor. */
    static void bore(long seed, Terrain.Column column, int x, int z, double base) {
        int minY = Terrain.Dim.OVERWORLD.minY;
        int cellX = Math.floorDiv(x, KNOLL), cellZ = Math.floorDiv(z, KNOLL);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = cellX - 1; i <= cellX + 1; i++) {
                for (int k = cellZ - 1; k <= cellZ + 1; k++) {
                    Knoll n = Knoll.of(seed, i, k);
                    if (n.radius == 0) continue;
                    double v = -(x - n.x) * n.sin + (z - n.z) * n.cos;
                    // through its own hill only, never on into the neighbours
                    if (Math.abs(v) > n.width * 1.15) continue;
                    double du = (x - n.x) * n.cos + (z - n.z) * n.sin - n.at - Math.sin(v / 7) * 1.6;
                    // a ragged bore, never a drilled circle
                    double r = n.radius * (1 + (Noise.noise(seed + 91, x / 6.0, z / 6.0) - .5) * .14) + (pass == 0 ? 1.4 : 0);
                    if (Math.abs(du) >= r) continue;
                    int floor = (int) base + n.step, half = (int) Math.round(Math.sqrt(r * r - du * du));
                    int middle = floor + (int) Math.round(n.radius * .8);
                    int from = Math.max(floor - (pass == 0 ? 2 : 0), middle - half), to = Math.min(column.ground, middle + half);
                    for (int y = from; y < to; y++) {
                        if (pass == 0) {
                            // turf stays turf; the rock under it shows round the mouth
                            if (y < column.ground - 1) column.blocks[y - minY] = STONE;
                        } else {
                            column.blocks[y - minY] = 0;
                        }
                    }
                    if (pass == 1 && from > minY && column.blocks[from - 1 - minY] == STONE && from >= floor) {
                        column.blocks[from - 1 - minY] = GRASS;
                    }
                }
            }
        }
    }
}
