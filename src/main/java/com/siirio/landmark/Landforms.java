package com.siirio.landmark;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the preview landforms stand. The landmark itself is its baked scene block for block, only moved up or down
 * as a whole; the ground around it is natural ground made level with it (see {@link Footprint}).
 */
final class Landforms {
    static final int CELL = 640;
    private static final int RADIUS = Scene.N / 2;
    /** World height of voxel 0 of a scene that is not lifted, so the preview's sea is vanilla's. */
    static final int SCENE_Y = 30;
    /** The voxel boundary of the preview's water surface. */
    static final int SEA_PLANE = 33;
    /** How many cells in a hundred try to hold a landform, on average: somewhat more here, fewer there. */
    private static final int OCCUPIED = 45;
    /** Every cell tries in country this cold: only a few landforms may stand in snow, so few tries succeed. */
    private static final double COLD = -.3;
    private static final int TRIES = 8;
    private static final int JITTER = CELL / 2 - 210;
    private static final int GRASS = 70, DIRT = 71;
    private static final boolean[] PLANT = new boolean[128];
    private static final Map<Key, Placement> PLACED = new ConcurrentHashMap<>();
    private static final Placement EMPTY = new Placement(null, 0);

    static {
        for (int material : new int[]{16, 17, 18, 19, 33, 34, 35, 36, 37, 38, 39, 40, 42, 43, 44, 77, 78, 82, 92, 93, 94, 95, 96, 97}) PLANT[material] = true;
    }

    private record Key(long seed, int x, int z) {
    }

    /** A landform in its cell: scene, centre, orientation, and how far the whole scene is moved up. */
    private record Placement(Terrain.Site site, int lift) {
        int sceneX(int x, int z) {
            return (int) site.localX(x, z) + RADIUS;
        }

        int sceneZ(int x, int z) {
            return (int) site.localZ(x, z) + RADIUS;
        }

        /** True inside the square, {@code margin} blocks wider each way. */
        boolean within(int x, int z, int margin) {
            if (site == null) return false;
            int sx = sceneX(x, z), sz = sceneZ(x, z);
            return sx >= -margin && sz >= -margin && sx < Scene.N + margin && sz < Scene.N + margin;
        }
    }

    private Landforms() {
    }

    static void clear() {
        PLACED.clear();
        IceRoads.clear();
    }

    private static Placement placement(long seed, int x, int z, Terrain.Climates climates) {
        Key key = new Key(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
        Placement placed = PLACED.get(key);
        // not computeIfAbsent: climate sampling is too slow to hold the map's lock
        if (placed == null) PLACED.put(key, placed = place(seed, key.x(), key.z(), climates));
        return placed;
    }

    /** Whether the cell tries to hold a landform at all. */
    private static boolean occupied(long seed, int cellX, int cellZ, Terrain.Climates climates) {
        boolean cold = climates.at(cellX * CELL + CELL / 2, cellZ * CELL + CELL / 2).temperature() < COLD;
        double crowd = cold ? 100 : OCCUPIED * (.6 + .8 * Noise.step(.25, .75, Noise.noise(seed + 36, cellX / 5.0, cellZ / 5.0)));
        return Math.floorMod(Noise.mix(seed, cellX, cellZ, 11), 100L) < crowd;
    }

    private static int[] centre(long seed, int cellX, int cellZ, int attempt) {
        long h = Noise.mix(seed, cellX, cellZ, 12 + attempt);
        return new int[]{cellX * CELL + CELL / 2 + (int) Math.floorMod(h, 2L * JITTER + 1) - JITTER,
                cellZ * CELL + CELL / 2 + (int) Math.floorMod(h >>> 16, 2L * JITTER + 1) - JITTER};
    }

    /**
     * False where the cell holding x,z cannot hold the named landmark, judged by climate alone: the cell does not
     * try, or none of its spots has a climate any of the landmark's scenes may stand in. Far cheaper than the
     * land sampling behind {@link #at}, and never false for a cell that does hold it.
     */
    static boolean mayHold(long seed, int x, int z, List<String> scenes, Terrain.Climates climates) {
        int cellX = Math.floorDiv(x, CELL), cellZ = Math.floorDiv(z, CELL);
        if (!occupied(seed, cellX, cellZ, climates)) return false;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            int[] centre = centre(seed, cellX, cellZ, attempt);
            // the middle of the footprint is one of the points the whole footprint is judged by
            Terrain.Climate c = climates.at(centre[0], centre[1]);
            for (String id : scenes) {
                if (!Settings.landmark(id)) continue;
                LandformRules.Rule rule = LandformRules.of(id);
                if (rule.fits(c, .15) && !(rule.coldest() >= -.45 && c.temperature() < -.42)) return true;
            }
        }
        return false;
    }

    /** Tries a few spots in the cell and takes the first where some scene fits the land. */
    private static Placement place(long seed, int cellX, int cellZ, Terrain.Climates climates) {
        if (!occupied(seed, cellX, cellZ, climates)) return EMPTY;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            int[] centre = centre(seed, cellX, cellZ, attempt);
            int cx = centre[0], cz = centre[1];
            // nothing else stands on the bare stone field
            if (Stones.region(seed, cx, cz)) continue;
            SiteFit.Ground ground = new SiteFit.Ground(seed, cx, cz, climates);
            // by landmark, so one baked from two seeds is no likelier than one baked from a single seed
            Map<String, List<String>> fitting = new LinkedHashMap<>();
            Map<String, SiteFit.Fit> fits = new java.util.HashMap<>();
            for (String id : Scene.INDEX.overworld()) {
                if (!Settings.landmark(id)) continue;
                LandformRules.Rule rule = LandformRules.of(id);
                if (!SiteFit.climate(rule, ground)) continue;
                SiteFit.Fit fit = SiteFit.fit(id, ground);
                if (fit == null) continue;
                fits.put(id, fit);
                fitting.computeIfAbsent(id.substring(0, id.lastIndexOf('_')), k -> new ArrayList<>()).add(id);
            }
            boolean river = !fitting.isEmpty() && onRiver(cx, cz, climates);
            long pick = Noise.mix(seed, cellX, cellZ, 17 + 31 * attempt);
            // a scene the rest of the site rules out leaves the others their chance
            for (String name : drawn(fitting, pick)) {
                List<String> seeds = fitting.get(name);
                String id = seeds.get((int) Math.floorMod(pick >>> 8, (long) seeds.size()));
                SiteFit.Need need = SiteFit.need(id);
                // rivers run through shores and seas, but a square of inland scene would dam them
                if (river && need != SiteFit.Need.CLIFF && need != SiteFit.Need.WATER && need != SiteFit.Need.SHORE
                        && need != SiteFit.Need.SLOPE) continue;
                if (!suitsSurroundings(LandformRules.of(id), cx, cz, RADIUS * 1.6, climates)) continue;
                SiteFit.Fit fit = fits.get(id);
                return new Placement(new Terrain.Site(null, id, cx, cz, fit.turn()), fit.lift());
            }
        }
        return EMPTY;
    }

    /** The fitting landmarks in a random order in which those that rarely find a site mostly come first. */
    private static List<String> drawn(Map<String, List<String>> fitting, long pick) {
        Map<String, Double> order = new java.util.HashMap<>();
        fitting.forEach((name, ids) -> {
            double draw = ((Noise.mix(pick, name.hashCode(), 0, 5) >>> 11) + 1) * 0x1p-53;
            int weight = switch (SiteFit.need(ids.get(0))) {
                // alpine_valley fits much of the high mountain country, so it is not one of the rare ones
                case WATER, SHORE, ALPINE -> 1;
                case FLAT, SLOPE -> 3;
                default -> 12;
            };
            order.put(name, -Math.log(draw) / weight);
        });
        List<String> names = new ArrayList<>(fitting.keySet());
        names.sort(java.util.Comparator.comparingDouble(order::get));
        return names;
    }

    /** The land around must be of the same sort: no green landmark inside snow country, no dunes in a forest. */
    private static boolean suitsSurroundings(LandformRules.Rule rule, int cx, int cz, double reach,
                                             Terrain.Climates climates) {
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            Terrain.Climate c = climates.at(cx + (int) (Math.cos(angle) * reach), cz + (int) (Math.sin(angle) * reach));
            // vanilla's snow line lies at temperature -.45
            if (!rule.fits(c, .1) || rule.coldest() >= -.45 && c.temperature() < -.42) return false;
        }
        return true;
    }

    /** True where a river runs anywhere under the square, which the landform would dam. */
    private static boolean onRiver(int cx, int cz, Terrain.Climates climates) {
        for (int dx = -RADIUS; dx <= RADIUS; dx += 16) {
            for (int dz = -RADIUS; dz <= RADIUS; dz += 16) {
                Terrain.Climate c = climates.at(cx + dx, cz + dz);
                if (c.continents() > -.1 && Math.abs(c.ridges()) < .035) return true;
            }
        }
        return false;
    }

    /** The landform of the cell holding x,z, or null where the cell is empty. */
    static Terrain.Site at(long seed, int x, int z, Terrain.Climates climates) {
        return placement(seed, x, z, climates).site();
    }

    /** True on and just beside a landmark, so no natural tree reaches into it. */
    static boolean inLandform(long seed, int x, int z, Terrain.Climates climates) {
        if (IceRoads.inside(seed, x, z, 8, climates)) return true;
        Placement placed = placement(seed, x, z, climates);
        return placed.site() != null && Footprint.of(placed.site().id()).distance(placed.sceneX(x, z), placed.sceneZ(x, z)) <= 8;
    }

    /** True where the landmark still stands: its own column, and not mostly given back to the land. */
    private static boolean covers(long seed, Placement placed, int x, int z) {
        if (placed.site() == null || !placed.within(x, z, 0)) return false;
        int sx = placed.sceneX(x, z), sz = placed.sceneZ(x, z);
        Footprint shape = Footprint.of(placed.site().id());
        return shape.owns(sx, sz) && (shape.compact || strength(seed, x, z, sx, sz) >= .5);
    }

    /** The lowest world height the scene owns at x,z, or MAX_VALUE on natural land. */
    static int floor(long seed, int x, int z, Terrain.Climates climates) {
        int ice = IceRoads.floor(seed, x, z, climates);
        if (ice != Integer.MAX_VALUE) return ice;
        Placement placed = placement(seed, x, z, climates);
        return covers(seed, placed, x, z) ? SCENE_Y + placed.lift() : Integer.MAX_VALUE;
    }

    /** The preview biome of the landform owning x,z, or null on natural land. */
    static String biome(long seed, int x, int z, Terrain.Climates climates) {
        if (IceRoads.inside(seed, x, z, 0, climates)) return IceRoads.BIOME;
        Placement placed = placement(seed, x, z, climates);
        return covers(seed, placed, x, z) ? Scene.INDEX.biomes().get(placed.site().id()) : null;
    }

    /** How a landform's scene maps into the world: voxel 0 lies at height {@code SCENE_Y + lift}. */
    record Frame(Terrain.Site site, int lift) {
    }

    /** The mapping of the landform in the cell holding x,z, or null where the cell is empty. */
    static Frame frame(long seed, int x, int z, Terrain.Climates climates) {
        Placement placed = placement(seed, x, z, climates);
        return placed == EMPTY ? null : new Frame(placed.site(), placed.lift());
    }

    /** First air above the scene's ground, looking past water and plants. */
    static int surface(byte[] voxel) {
        int top = Scene.N - 1;
        while (top > 0 && (voxel[top] == 0 || Terrain.liquid(voxel[top]) || PLANT[voxel[top]])) top--;
        return top + 1;
    }

    /** The highest water voxel of a scene column, or -1. */
    static int waterTop(byte[] voxel) {
        int v = Scene.N - 1;
        while (v >= 0 && voxel[v] != 8) v--;
        return v;
    }

    /** The preview's grass and dirt are real grass and dirt, not whatever the biome would put there. */
    static byte block(byte material) {
        return material == 1 ? GRASS : material == 2 ? DIRT : material;
    }

    static void fill(long seed, Terrain.Column column, int x, int z, Terrain.Climates climates, Terrain.Scratch scratch) {
        if (IceRoads.fill(seed, column, x, z, climates)) return;
        Placement placed = placement(seed, x, z, climates);
        if (placed == EMPTY || !placed.within(x, z, 0)
                || !Scene.get(placed.site().id()).has(placed.sceneX(x, z), placed.sceneZ(x, z))) {
            Terrain.Climate climate = climates.at(x, z);
            Land.fill(seed, column, x, z, climate, (int) Land.height(seed, x, z, climate));
            Stones.raise(seed, column, x, z, climates);
            return;
        }
        Footprint shape = Footprint.of(placed.site().id());
        int sx = placed.sceneX(x, z), sz = placed.sceneZ(x, z);
        double strength = shape.compact ? 1 : strength(seed, x, z, sx, sz);
        // raised water and its banks stand whole or not at all
        if (shape.bank(sx, sz) && strength > .25) strength = 1;
        // a bridged gorge is its own shape or nothing: sinking it into the land smears its walls and bridges
        if (strength > .25 && placed.site().id().startsWith("bridge_valley")) strength = 1;
        // the gorge and its bridges are pasted as baked, whatever the land does around them
        if (placed.site().id().startsWith("bridge_valley") && bridged(sx, sz)) {
            exact(column, placed, x, z, scratch.voxels[0]);
        } else if (shape.owns(sx, sz)) {
            int water = shape.water(sx, sz);
            if (strength >= 1 || water >= 0 && strength > .5) {
                exact(column, placed, x, z, scratch.voxels[0]);
            } else {
                eased(seed, column, placed, x, z, climates.at(x, z), strength, scratch.voxels[0]);
            }
        } else {
            ground(seed, column, placed, x, z, climates.at(x, z), strength);
        }
    }

    /**
     * The inner part of the bridge valley: its three bridges (scene z 38 to 158) with the walls that carry them, as
     * a rounded square, so that only the corners and the rim are left to blend.
     */
    private static boolean bridged(int sx, int sz) {
        double across = (sx - Scene.N / 2.0) / 96, along = (sz - 100) / 88.0;
        return across * across * across * across + along * along * along * along <= 1;
    }

    /**
     * How fully the scene stands at a column: 1 at its heart, 0 at the square's edge and beyond. The reach differs
     * from direction to direction, so the outline is lobed: neither the square nor a circle.
     */
    private static double strength(long seed, int x, int z, int sx, int sz) {
        double dx = sx - Scene.N / 2.0, dz = sz - Scene.N / 2.0, out = Math.hypot(dx, dz);
        double cos = out == 0 ? 1 : dx / out, sin = out == 0 ? 0 : dz / out;
        // a different outline in every cell
        double own = Math.floorMod(Noise.mix(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL), 47), 997L);
        double lobes = Noise.noise(seed + 47, own + cos * 2.6, sin * 2.6) - .5;
        double reach = 98 + 66 * lobes + (Noise.noise(seed + 48, x / 21.0, z / 21.0) - .5) * 26;
        int inset = Math.min(Math.min(sx, Scene.N - 1 - sx), Math.min(sz, Scene.N - 1 - sz));
        double wander = (Noise.noise(seed + 49, x / 13.0, z / 13.0) - .5) * 14;
        return (1 - Noise.step(reach - 30, reach + 8, out)) * Noise.step(0, 16, inset + wander);
    }

    /** The landmark's shape sinking into the natural ground, its own surface kept on top. */
    private static void eased(long seed, Terrain.Column column, Placement placed, int x, int z,
                              Terrain.Climate climate, double strength, byte[] voxel) {
        int natural = (int) Land.height(seed, x, z, climate);
        Scene.get(placed.site().id()).column(placed.sceneX(x, z), placed.sceneZ(x, z), voxel);
        int bottom = SCENE_Y + placed.lift(), top = surface(voxel);
        int height = (int) Math.round(Noise.lerp(natural, bottom + top, strength));
        // dry land must not dip under the sea, or it fills with stray pools
        if (Footprint.of(placed.site().id()).water(placed.sceneX(x, z), placed.sceneZ(x, z)) < 0 && natural >= Terrain.SEA) {
            height = Math.max(height, Terrain.SEA);
        }
        Land.fill(seed, column, x, z, climate, height, natural);
        // the scene's surface gives way to the land's own in patches, not along a line
        if (strength < .15 + .5 * Noise.noise(seed + 50, x / 7.0, z / 7.0)) return;
        int minY = Terrain.Dim.OVERWORLD.minY, shift = bottom + top - height;
        for (int y = Math.max(minY, Math.min(height, bottom) - 6); y < height; y++) {
            int v = y - bottom + shift;
            if (v >= 0 && v < Scene.N && voxel[v] != 0) column.blocks[y - minY] = block(voxel[v]);
        }
    }

    /** The scene's own column: its voxels as they are, rock below, nothing above. */
    private static void exact(Terrain.Column column, Placement placed, int x, int z, byte[] voxel) {
        Terrain.Dim dim = Terrain.Dim.OVERWORLD;
        Scene.get(placed.site().id()).column(placed.sceneX(x, z), placed.sceneZ(x, z), voxel);
        int bottom = SCENE_Y + placed.lift();
        Terrain.fill(column.blocks, 0, bottom - dim.minY, Terrain.ROCK);
        for (int v = 0; v < Scene.N; v++) {
            int i = bottom + v - dim.minY;
            if (i >= 0 && i < dim.height) column.blocks[i] = block(voxel[v]);
        }
        column.bottom = bottom;
        column.ground = bottom + surface(voxel);
    }

    /** The scene's floor: natural ground, level with the landmark beside it and the natural height farther off. */
    private static void ground(long seed, Terrain.Column column, Placement placed, int x, int z,
                               Terrain.Climate climate, double strength) {
        double natural = Land.height(seed, x, z, climate);
        Footprint shape = Footprint.of(placed.site().id());
        int sx = placed.sceneX(x, z), sz = placed.sceneZ(x, z);
        double level = SCENE_Y + placed.lift() + shape.top(sx, sz);
        // a dry floor sunk under the sea would be flooded
        if (shape.water(sx, sz) < 0) level = Math.max(level, Terrain.SEA);
        double away = shape.distance(sx, sz);
        double width = Math.min(100, Math.max(24 + 40 * Noise.noise(seed + 45, x / 41.0, z / 41.0), 2.5 * Math.abs(level - natural)));
        double walked = away + (Noise.noise(seed + 43, x / 17.0, z / 17.0) - .5) * Math.min(away, 14);
        double weight = Math.max(Noise.step(4, 4 + width, walked), 1 - (shape.compact ? strength(seed, x, z, sx, sz) : strength));
        int ground = (int) Math.round(Noise.lerp(level, natural, weight));
        Land.fill(seed, column, x, z, climate, ground, natural);
        // the scene's own sea goes on over its floor
        if (shape.water(sx, sz) >= 0 && ground < Terrain.SEA) {
            Terrain.fill(column.blocks, ground - Terrain.Dim.OVERWORLD.minY, Terrain.SEA - Terrain.Dim.OVERWORLD.minY, 8);
        }
    }
}
