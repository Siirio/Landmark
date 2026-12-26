package com.siirio.landmark;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether the natural land already suits a landform. A scene is placed as baked, so the land must meet its
 * border: the site, the orientation and the height offset are chosen where the two agree.
 */
final class SiteFit {
    /**
     * CUT is a hollow in highland, CLIFF a high coast, FLAT stands on dry ground, PEAK in mountain country,
     * WATER in open water, SHORE and SLOPE along a coast. HOLE is a sinkhole in any dry land, STEP a wall where
     * the land already rises across the square, GORGE a deep canyon through mountains.
     */
    enum Need { CUT, CLIFF, FLAT, PEAK, WATER, SHORE, SLOPE, HOLE, STEP, GORGE, ALPINE }

    /** For PEAK only: the scene's surface voxels at its edge and at its summit. */
    private record Shape(Need need, int rim, int peak) {
    }

    private static final Map<String, Shape> SHAPES = new HashMap<>();
    /** Mountain land must already heap up to this share of a peak scene's own rise. */
    private static final double HEAPED = .5;
    /** The land meets a scene when it is within this many blocks of its border at this share of the points. */
    private static final int STEP_ALLOWED = 32;
    private static final double AGREE = .75;
    /** A dry scene's floor lies at most this far under the sea, so no hollow is sunk into a lowland. */
    private static final int SUNK = 8;
    /** A walled valley's floor may lie this far under the sea: it is cut through mountains. */
    private static final int ALPINE_SUNK = 40;
    /** A wall or a gorge through mountains meets the land less exactly; the ground around makes up the rest. */
    private static final int STEEP_STEP_ALLOWED = 48;
    private static final double STEP_AGREE = .65, GORGE_AGREE = .75;
    /** A scene whose border is this much open sea keeps its own sea level. */
    private static final double SEA_EDGE = .05;
    /** Grid points from the centre to the rim, each way. */
    private static final int GRID = 4;
    private static final int RADIUS = Scene.N / 2;
    /** Border points from the centre along each side; symmetric, so every turn asks the same places. */
    private static final int[] BORDER = border();

    static {
        shape(Need.CUT, 0, 0, "deep_meanders", "103_amphitheatre_of_spires", "109_branching_canyons",
                "karst_and_sinkhole", "120_skylight_cavern", "124_walled_basin", "118_horseshoe_falls",
                "125_double_gorge_falls", "great_fall", "tree_hall", "giant_footprint");
        shape(Need.GORGE, 0, 0, "bridge_valley");
        shape(Need.ALPINE, 0, 0, "alpine_valley");
        shape(Need.HOLE, 0, 0, "101_great_blue_hole");
        shape(Need.STEP, 0, 0, "107_ledge_wall");
        shape(Need.CLIFF, 0, 0, "fjord", "saved_fjord", "sea_cliffs");
        shape(Need.PEAK, 41, 220, "113_horn_peak", "128_great_massif");
        shape(Need.PEAK, 41, 200, "granite_spires", "window_mountain");
        shape(Need.PEAK, 41, 165, "dragon_spine_ridge", "115_leaning_mountain");
        shape(Need.PEAK, 36, 125, "117_spilling_lake");
        shape(Need.WATER, 0, 0, "island_chain", "110_table_islands", "stepped_sea", "broken_crown",
                "terrace_pools", "sky_roots", "mirror_pillars", "ring_island");
        shape(Need.SHORE, 0, 0, "127_shattered_coast", "seven_sisters", "braided_delta", "whale_bone_coast",
                "102_honeycomb_pits", "114_lattice_cliffs", "golden_sentinel");
        shape(Need.SLOPE, 0, 0, "basalt_staircase");
    }

    private static void shape(Need need, int rim, int peak, String... names) {
        for (String name : names) SHAPES.put(name, new Shape(need, rim, peak));
    }

    private static Shape shape(String id) {
        Shape shape = SHAPES.get(id);
        if (shape == null) shape = SHAPES.get(id.substring(0, id.lastIndexOf('_')));
        // everything else is a dry thing that stands on land
        return shape != null ? shape : new Shape(Need.FLAT, 0, 0);
    }

    static Need need(String id) {
        return shape(id).need();
    }

    /** How a scene sits on a fitting site: its orientation and how far the whole scene is moved up. */
    record Fit(int turn, int lift) {
    }

    private static int[] border() {
        int[] along = new int[15];
        for (int i = 0; i < along.length; i++) along[i] = -RADIUS + i * 16;
        along[14] = RADIUS;
        return along;
    }

    /** The natural land sampled over a footprint and along its border. */
    static final class Ground {
        private final double[] all, rim;
        final double water, core;
        final Terrain.Climate[] climates;
        /** Border points as offsets from the centre, and the land's height there. */
        private final int[][] border;
        private final double[] heights;

        Ground(long seed, int cx, int cz, Terrain.Climates climates) {
            int most = (2 * GRID + 1) * (2 * GRID + 1), n = 0, edges = 0, drowned = 0, inner = 0;
            double middle = 0;
            double[] sampled = new double[most], outer = new double[most];
            Terrain.Climate[] seen = new Terrain.Climate[most];
            for (int i = -GRID; i <= GRID; i++) {
                for (int j = -GRID; j <= GRID; j++) {
                    int d = i * i + j * j;
                    if (d > GRID * GRID) continue;
                    int x = cx + i * RADIUS / GRID, z = cz + j * RADIUS / GRID;
                    Terrain.Climate c = climates.at(x, z);
                    double height = Land.height(seed, x, z, c);
                    if (d * 3 >= GRID * GRID) outer[edges++] = height;
                    else {
                        middle += height;
                        inner++;
                    }
                    if (height < Terrain.SEA) drowned++;
                    seen[n] = c;
                    sampled[n++] = height;
                }
            }
            all = Arrays.copyOf(sampled, n);
            rim = Arrays.copyOf(outer, edges);
            Arrays.sort(all);
            Arrays.sort(rim);
            water = (double) drowned / n;
            core = middle / inner;
            this.climates = Arrays.copyOf(seen, n);
            border = new int[4 * BORDER.length][];
            heights = new double[border.length];
            for (int i = 0; i < BORDER.length; i++) {
                int t = BORDER[i];
                int[][] sides = {{t, -RADIUS}, {t, RADIUS}, {-RADIUS, t}, {RADIUS, t}};
                for (int s = 0; s < 4; s++) {
                    int x = cx + sides[s][0], z = cz + sides[s][1];
                    border[4 * i + s] = sides[s];
                    heights[4 * i + s] = Land.height(seed, x, z, climates.at(x, z));
                }
            }
        }

        private double at(double share) {
            return all[(int) Math.round(share * (all.length - 1))];
        }

        private double edge(double share) {
            return rim[(int) Math.round(share * (rim.length - 1))];
        }
    }

    /**
     * A scene's border columns (ground voxel height, or -1 where empty, and whether the sea stands there), and the
     * heights of its floor and summit.
     */
    private record Profile(int[] top, boolean[] sea, double seaShare, int floor, int highest) {
        static int slot(int x, int z) {
            x = Math.max(0, Math.min(Scene.N - 1, x));
            z = Math.max(0, Math.min(Scene.N - 1, z));
            return z == 0 ? x : z == Scene.N - 1 ? Scene.N + x : x == 0 ? 2 * Scene.N + z : 3 * Scene.N + z;
        }

        static Profile read(String id) {
            Scene scene = Scene.get(id);
            byte[] voxel = new byte[Scene.N];
            int[] top = new int[4 * Scene.N];
            boolean[] sea = new boolean[top.length];
            int wet = 0, highest = 0, columns = 0;
            int[] heights = new int[Scene.N * Scene.N];
            for (int x = 0; x < Scene.N; x++) {
                for (int z = 0; z < Scene.N; z++) {
                    boolean edge = x == 0 || z == 0 || x == Scene.N - 1 || z == Scene.N - 1;
                    scene.column(x, z, voxel);
                    int surface = Landforms.surface(voxel);
                    highest = Math.max(highest, surface);
                    if (scene.has(x, z)) heights[columns++] = surface;
                    if (!edge) continue;
                    int slot = slot(x, z);
                    top[slot] = scene.has(x, z) ? surface : -1;
                    sea[slot] = Landforms.waterTop(voxel) == Landforms.SEA_PLANE - 1;
                    if (sea[slot]) wet++;
                }
            }
            Arrays.sort(heights, 0, columns);
            // the floor is where the lowest twentieth ends: single shafts and cracks do not count
            return new Profile(top, sea, wet / (4.0 * Scene.N - 4), heights[columns / 20], highest);
        }
    }

    private static final Map<String, Profile> PROFILES = new ConcurrentHashMap<>();

    /** The climate of the whole footprint, not of its centre alone. */
    static boolean climate(LandformRules.Rule rule, Ground ground) {
        for (Terrain.Climate c : ground.climates) {
            // vanilla's snow line lies at temperature -.45
            if (!rule.fits(c, .15) || rule.coldest() >= -.45 && c.temperature() < -.42) return false;
        }
        return true;
    }

    /** Where the scene sits on this ground, or null where the ground does not suit it. */
    static Fit fit(String id, Ground ground) {
        Shape shape = shape(id);
        boolean suits = switch (shape.need()) {
            case CUT -> ground.water == 0;
            case CLIFF -> ground.water >= .1 && ground.water <= .65;
            case FLAT -> ground.water <= .03;
            // a summit goes where the land already heaps up, not into a hollow between mountains
            case PEAK -> ground.water == 0 && ground.at(.5) >= 100 && ground.core >= ground.edge(.65)
                    && ground.at(1) + 40 - ground.edge(.5) >= HEAPED * (shape.peak() - shape.rim());
            case WATER -> ground.water >= .9 && ground.at(.95) <= Terrain.SEA + 4;
            case SHORE -> ground.water >= .2 && ground.water <= .8;
            case SLOPE -> ground.water > 0;
            case HOLE -> ground.water == 0;
            case STEP -> ground.water == 0 && ground.at(1) - ground.at(0) >= 80;
            case GORGE -> ground.water == 0 && ground.at(.1) >= 115;
            // alpine_valley's own walls: only land as high as they are takes it
            case ALPINE -> ground.water == 0 && ground.at(.1) >= 135;
        };
        if (!suits) return null;
        Profile profile = PROFILES.computeIfAbsent(id, Profile::read);
        boolean level = profile.seaShare() >= SEA_EDGE || shape.need() == Need.CLIFF || shape.need() == Need.WATER
                || shape.need() == Need.SHORE || shape.need() == Need.SLOPE;
        boolean deep = shape.need() == Need.GORGE || shape.need() == Need.ALPINE;
        int allowed = deep || shape.need() == Need.STEP ? STEEP_STEP_ALLOWED : STEP_ALLOWED;
        double agree = shape.need() == Need.STEP || shape.need() == Need.ALPINE ? STEP_AGREE
                : shape.need() == Need.GORGE ? GORGE_AGREE : AGREE;
        int points = ground.border.length;
        int[] slot = new int[points];
        double[] rise = new double[points];
        Fit best = null;
        double most = 0;
        for (int turn = 0; turn < 8; turn++) {
            Terrain.Site site = new Terrain.Site(null, null, 0, 0, turn);
            int n = 0;
            for (int i = 0; i < points; i++) {
                int x = ground.border[i][0], z = ground.border[i][1];
                slot[i] = Profile.slot((int) site.localX(x, z) + RADIUS, (int) site.localZ(x, z) + RADIUS);
                if (profile.top()[slot[i]] >= 0 && !profile.sea()[slot[i]]) {
                    rise[n++] = ground.heights[i] - Landforms.SCENE_Y - profile.top()[slot[i]];
                }
            }
            int lift = 0;
            if (!level && n > 0) {
                Arrays.sort(rise, 0, n);
                lift = (int) Math.round(rise[n / 2]);
            }
            int bottom = Landforms.SCENE_Y + lift;
            // the whole scene stays inside the world
            if (bottom < Terrain.Dim.OVERWORLD.minY + 5
                    || bottom + profile.highest() >= Terrain.Dim.OVERWORLD.minY + Terrain.Dim.OVERWORLD.height) continue;
            // a sinkhole is a pit by nature, so its depth is no reason against it
            int sunk = shape.need() == Need.ALPINE ? ALPINE_SUNK : SUNK;
            if (!level && shape.need() != Need.HOLE && bottom + profile.floor() < Terrain.SEA - sunk) continue;
            int asked = 0, met = 0;
            double off = 0;
            for (int i = 0; i < points; i++) {
                int top = profile.top()[slot[i]];
                if (top < 0) continue;
                double step = step(ground.heights[i], bottom + top, profile.sea()[slot[i]]);
                asked++;
                if (step <= allowed) met++;
                off += step;
            }
            double share = asked == 0 ? 1 : (double) met / asked;
            double score = share - off / Math.max(1, asked) / 10000;
            if (share >= agree && (best == null || score > most)) {
                most = score;
                best = new Fit(turn, lift);
            }
        }
        return best;
    }

    /** How far the land is from meeting a border column whose first air is at {@code edge}. */
    private static double step(double land, int edge, boolean sea) {
        // open sea wants sea or a low shore beside it
        if (sea) return Math.max(0, land - (Terrain.SEA + 3));
        // a sea floor beside a sea floor is hidden under water
        if (edge < Terrain.SEA && land < Terrain.SEA) return Math.max(0, Math.abs(edge - land) - 24);
        return Math.abs(Math.max(edge, Terrain.SEA) - land);
    }
}
