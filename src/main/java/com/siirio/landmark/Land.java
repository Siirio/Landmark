package com.siirio.landmark;

/** The natural land under and between the landforms: its height and what it is made of. */
final class Land {
    /** Base height by continentalness, on vanilla's biome bands: mushroom isle, deep ocean, coast, inland. */
    private static final double[][] CONTINENT = {{-1.1, 68}, {-1.03, 68}, {-.96, 20}, {-.7, 16}, {-.455, 27},
            {-.3, 42}, {-.19, 54}, {-.15, 62}, {-.11, 66}, {.03, 71}, {.3, 82}, {.55, 98}, {1, 118}};
    private static final double[][] RELIEF = {{-1, 26}, {-.4, 22}, {0, 12}, {.4, 4}, {1, 3}};
    /** How much |ridges| changes per block, roughly; only used to tell how steep a river gorge is. */
    private static final double RIDGE_SLOPE = .0015;
    private static final double CLIFF = 1.1;

    static final int SNOW = 6;
    private static final int STONE = 3, ANDESITE = 4, SANDSTONE = 5, SAND = 7, MUD = 10, TERRACOTTA = 11,
            ORANGE = 12, RED = 13, WHITE = 14, GRAVEL = 20, ICE = 21, DEEPSLATE = 65, BROWN = 69;
    private static final int MOSS = 15, GRASS = 70, DIRT = 71, MUD_BRICKS = 84;
    static final int CALCITE = 22, DIORITE = 80;
    private static final int[] ROCKS = {STONE, STONE, STONE, ANDESITE};
    private static final int[] RED_ROCKS = {TERRACOTTA, ORANGE, TERRACOTTA, RED, BROWN, SANDSTONE, WHITE, MUD};

    private Land() {
    }

    /**
     * Continents from continentalness, mountain chains where erosion is low, plateaus, hills and plains, an
     * uneven ocean floor with islands, and river valleys where ridges is near zero.
     */
    static double height(long seed, int x, int z, Terrain.Climate climate) {
        return Terraces.height(seed, x, z, climate, base(seed, x, z, climate));
    }

    /** The land before travertine and warrens are laid on it. */
    static double base(long seed, int x, int z, Terrain.Climate climate) {
        double height = valleys(seed, x, z, climate);
        height = ladders(seed, x, z, climate, height);
        return fieldAt(seed, x, z, climate, height) ? 66 + 3 * Math.floor((height - 66) / 3) : height;
    }

    /**
     * Laddered country: hillsides and valley walls broken into broad flat treads and short rock risers. A region
     * eases into it, so it has no edge.
     */
    private static double ladders(long seed, int x, int z, Terrain.Climate climate, double height) {
        double share = Noise.step(.54, .66, Noise.noise(seed + 72, x / 700.0, z / 700.0))
                * Noise.step(-.08, .05, climate.continents());
        // only patches of a slope, and only low down: never a whole mountain
        share *= Noise.step(.57, .69, Noise.noise(seed + 78, x / 130.0, z / 130.0)) * (1 - Noise.step(105, 135, height));
        if (share <= 0 || height <= 66) return height;
        double rung = (height - 66) / 8, tread = 66 + 8 * (Math.floor(rung) + Noise.step(.7, .95, rung - Math.floor(rung)));
        return Noise.lerp(height, tread, share * Noise.step(66, 70, height));
    }

    /** Terraced grass fields: low steps held up by mud-brick walls, on mild, green, gentle country. */
    private static boolean fieldAt(long seed, int x, int z, Terrain.Climate climate, double height) {
        double t = climate.temperature();
        return height >= 66 && height < 125 && t > -.15 && t < .55 && climate.humidity() > -.3
                && climate.continents() > .03 && climate.erosion() > -.25 && river(climate) > .07
                && Noise.noise(seed + 73, x / 340.0, z / 340.0) > .66;
    }

    private static double valleys(long seed, int x, int z, Terrain.Climate climate) {
        double height = uplift(seed, x, z, climate);
        double a = river(climate), edge = valleyEdge(height);
        if (a >= edge) return height + near(seed, x, z, climate, a, height);
        double floor = 64.2 + 2 * Noise.noise(seed + 9, x / 23.0, z / 23.0);
        if (height > floor) {
            // broad soft valleys in the lowlands, narrow steep-walled gorges through high land
            double wall = Math.pow(Noise.step(.04, edge, a), Noise.lerp(1.05, .8, Noise.step(80, 170, height)));
            height = Noise.lerp(floor, height, wall);
        }
        double bed = 55 + 3 * Noise.noise(seed + 10, x / 31.0, z / 31.0);
        // the water's edge wanders a little; the valley walls do not take this noise, or a steep one turns to lumps
        double water = a + (Noise.noise(seed + 7, x / 60.0, z / 60.0) - .5) * .006;
        if (height > bed) height = Noise.lerp(height, bed, 1 - Noise.step(.016, .046, water));
        return Math.max(height + near(seed, x, z, climate, a, height), ice(seed, x, z, climate));
    }

    /**
     * Near things to walk to, added after the valleys are laid so their broad floors are not left as tables. They
     * reach the coast, keep off the river and off high ground, and dip only where there is
     * height to spare, so they make no ponds.
     */
    private static double near(long seed, int x, int z, Terrain.Climate climate, double a, double height) {
        double c = climate.continents();
        double share = Noise.step(-.13, -.02, c) * (1 - Noise.step(105, 150, height)) * Noise.step(.046, .085, a);
        if (share <= 0) return 0;
        double feature = Relief.features(seed, x, z) * share;
        return feature > 0 ? feature : feature * Noise.step(65, 80, height);
    }

    /** Half width of a glacier in river() units, a little past the river's own water edge at .046. */
    private static final double ICE_EDGE = .065;
    private static final int BED = 52;

    /**
     * The top of the ice lying in a river bed through cold mountains, or 0 where none reaches. It is as wide as
     * the river there, domed in the middle, and thins downhill until the river comes out from under it.
     */
    private static double ice(long seed, int x, int z, Terrain.Climate climate) {
        double a = river(climate) + (Noise.noise(seed + 7, x / 60.0, z / 60.0) - .5) * .006;
        if (a >= ICE_EDGE) return 0;
        double g = Noise.step(-.3, -.45, climate.temperature()) * Noise.step(-.05, -.4, climate.erosion())
                * Noise.step(-.15, .15, climate.continents());
        double across = 1 - a * a / (ICE_EDGE * ICE_EDGE);
        return g <= 0 ? 0 : 55 + g * (9 + 13 * across);
    }

    /** Packed ice from the river bed up under a snow skin, split by crevasses; nothing wet inside. */
    private static void glacier(long seed, Terrain.Column column, int x, int z, int ground) {
        boolean crevasse = Math.abs(Noise.noise(seed + 52, x / 14.0, z / 14.0) - .5) < .03
                && Noise.noise(seed + 53, x / 60.0, z / 60.0) > .45;
        // never cut down to the water level, or the cracks would fill
        int top = crevasse ? Math.max(Math.min(ground, Terrain.SEA + 1), ground - 7) : ground;
        int minY = Terrain.Dim.OVERWORLD.minY;
        Terrain.fill(column.blocks, top - minY, ground - minY, Terrain.AIR);
        column.ground = top;
        Terrain.fill(column.blocks, BED - minY, top - minY, ICE);
        if (!crevasse) paint(column, top, 2, SNOW);
    }

    /** Distance from the river's middle line, in units that grow with its width. */
    static double river(Terrain.Climate climate) {
        // narrow upstream, wide towards the coast
        return Math.abs(climate.ridges()) / Noise.lerp(2.1, .55, Noise.step(-.15, .45, climate.continents()));
    }

    private static double valleyEdge(double height) {
        return Noise.lerp(.3, .2, Noise.step(80, 170, height));
    }

    /** The land before rivers cut into it. */
    private static double uplift(long seed, int x, int z, Terrain.Climate climate) {
        double c = climate.continents(), e = climate.erosion();
        double wx = x + (Noise.noise(seed + 1, x / 120.0, z / 120.0) - .5) * 90;
        double wz = z + (Noise.noise(seed + 2, x / 120.0, z / 120.0) - .5) * 90;
        // bays, headlands and skerries: the coast is far more broken than the continent noise alone draws it
        double ragged = (Noise.eroded(seed + 37, x / 240.0, z / 240.0, 4) - .47) * .16 * Noise.step(.3, .05, Math.abs(c + .15));
        double base = spline(CONTINENT, c + ragged);
        double inland = Noise.step(-.16, .12, c);
        double windswept = Noise.step(.42, .47, e) * (1 - Noise.step(.55, .6, e));
        double relief = (spline(RELIEF, e) + 18 * windswept) * (.25 + .75 * inland);
        double height = base + (Noise.eroded(seed, wx / 230, wz / 230, 4) - .47) * 2.6 * relief
                + (Noise.noise(seed, x / 37.0, z / 37.0) - .5) * .25 * relief
                + (Noise.noise(seed + 3, x / 13.0, z / 13.0) - .5) * 1.5;

        double mountain = Noise.step(-.05, -.7, e) * Noise.step(-.15, .25, c);
        if (mountain > 0) {
            double main = ridge(seed + 11, wx / 420, wz / 420), side = ridge(seed + 12, wx / 150, wz / 150);
            double peak = Math.max(0, 1 - Math.abs(3 * Math.abs(climate.ridges()) - 2));
            height += mountain * (40 + 125 * main * main * (.6 + .4 * side) + 35 * peak
                    + (Noise.eroded(seed + 13, wx / 70, wz / 70, 4) - .47) * 55);
        }

        // the middle level: hills, valleys, steps and ridges, leaving mountain country as it is and easing off
        // towards rivers and the coast
        double middle = Noise.step(-.1, .08, c) * Noise.step(-.45, -.15, e)
                * (.35 + .65 * Noise.step(.02, .1, Math.abs(climate.ridges())));
        // lifted a little, so its valleys stay above water
        // the bolder shapes and the small features keep off mountain country, which is high enough
        if (middle > 0) height += (Relief.at(seed, wx, wz) * (1 + .4 * (1 - mountain)) + 9) * middle;

        // inland hollows stay dry, so lowlands are not peppered with ponds
        double dip = 67 - height;
        if (dip > 0) height = Noise.lerp(height, 67 - dip * .3, Noise.step(-.08, .04, c));

        // highlands gather around the ranges, so peaks do not rise straight out of a plain
        double foothill = Noise.step(.3, -.45, e) * Noise.step(-.15, .25, c);
        if (foothill > 0) height += foothill * (14 + 40 * Noise.eroded(seed + 32, wx / 190, wz / 190, 4));

        // tablelands: two terraces up a ragged, gullied edge, the hills kept on top
        double plateau = Noise.noise(seed + 4, wx / 800, wz / 800)
                + (Noise.eroded(seed + 33, wx / 110, wz / 110, 3) - .47) * .09;
        plateau = (Noise.step(.66, .68, plateau) + Noise.step(.71, .73, plateau)) * Noise.step(-.05, .1, c)
                * Noise.step(-.35, -.15, e) * (1 - Noise.step(.3, .45, e));
        if (plateau > 0) height += 19 * plateau;

        double ocean = c > -1.02 ? 1 - Noise.step(-.3, -.17, c) : 0;
        if (ocean > 0) {
            height += (Noise.eroded(seed + 14, wx / 170, wz / 170, 4) - .47) * 18 * ocean;
            double island = ocean * Noise.step(.66, .82, .7 * Noise.noise(seed + 5, wx / 300, wz / 300)
                    + .3 * Noise.noise(seed + 6, wx / 70, wz / 70));
            if (island > 0) {
                height = Noise.lerp(height, 64 + 34 * Noise.eroded(seed + 15, wx / 90, wz / 90, 4), island);
            }
        }
        // the shore steps clear of sea level, so coasts do not crumble into specks of sand and water
        double off = height - (Terrain.SEA + .2);
        if (Math.abs(off) < 3) height = Terrain.SEA + .2 + Math.copySign(3 * Math.sqrt(Math.abs(off) / 3), off);
        // sea cliffs: along some coasts whatever is land at all stands high, so it falls straight into the water
        double cliffs = Noise.step(.5, .56, Noise.noise(seed + 70, x / 480.0, z / 480.0));
        if (cliffs > 0) {
            double brow = 84 + 26 * Noise.noise(seed + 75, x / 90.0, z / 90.0);
            double stand = cliffs * Noise.step(Terrain.SEA - .1, Terrain.SEA + .3, height) * (1 - Noise.step(-.01, .16, c));
            if (brow > height) height = Noise.lerp(height, brow, stand);
        }
        // peaks flatten out softly a little above 300
        return height > 250 ? 250 + 70 * (1 - Math.exp((250 - height) / 70)) : height;
    }

    /** Sharp crest lines, 0..1. */
    private static double ridge(long seed, double x, double z) {
        return 1 - Math.abs(2 * Noise.noise(seed, x, z) - 1);
    }

    private static double spline(double[][] points, double x) {
        int i = 1;
        while (i < points.length - 1 && x > points[i][0]) i++;
        double[] a = points[i - 1], b = points[i];
        return Noise.lerp(a[1], b[1], Math.max(0, Math.min(1, (x - a[0]) / (b[0] - a[0]))));
    }

    /** Writes the natural column whose first air block is at {@code ground}. */
    static void fill(long seed, Terrain.Column column, int x, int z, Terrain.Climate climate, int ground) {
        fill(seed, column, x, z, climate, ground, ground);
    }

    /** As above on reshaped land: {@code natural} is what the land stood at, and decides where bare rock shows. */
    static void fill(long seed, Terrain.Column column, int x, int z, Terrain.Climate climate, int ground, double natural) {
        Terrain.fill(column.blocks, 0, ground - Terrain.Dim.OVERWORLD.minY, Terrain.ROCK);
        column.ground = ground;
        double ice = ice(seed, x, z, climate);
        // land cut below the river bed (a landmark skirt, a gorge) has no ice left to lie on it
        if (ice > 58 && ground > BED && ground <= ice + .5) {
            glacier(seed, column, x, z, ground);
            return;
        }
        natural(seed, column, x, z, climate, ground, (int) natural);
        if (!Terraces.region(seed, x, z)) {
            pillar(seed, column, x, z, climate);
            return;
        }
        double base = base(seed, x, z, climate);
        // the bare field takes no pillar: only its own stones
        if (Stones.share(seed, x, z, climate, base) > 0) {
            return;
        }
        // pools and holes belong to untouched land, never to a landmark's levelled floor
        boolean untouched = ground == (int) Terraces.height(seed, x, z, climate, base);
        if (untouched && Terraces.travertine(seed, x, z, climate, base)) {
            Terraces.paintPool(seed, column, x, z, climate, ground, base);
        } else if (untouched && Terraces.warren(seed, x, z, climate, base) > .5) {
            Terraces.bore(seed, column, x, z, base);
        } else {
            pillar(seed, column, x, z, climate);
        }
    }

    private static void natural(long seed, Terrain.Column column, int x, int z, Terrain.Climate climate, int ground,
                                int was) {
        double t = climate.temperature(), humidity = climate.humidity();
        double patch = Noise.noise(seed + 20, x / 17.0, z / 17.0);
        double broad = Noise.noise(seed + 35, x / 70.0, z / 70.0) + (patch - .5) * .15;
        if (ground <= Terrain.SEA + 2 && (climate.continents() < -.09 || Math.abs(climate.ridges()) < .05)) {
            shore(column, climate, ground, broad);
            // pale boulders along the water through the taiga
            if (t > -.5 && t < .25 && ground > Terrain.SEA - 3 && patch > .52) {
                paint(column, ground, 2, patch > .66 ? CALCITE : DIORITE);
            }
            return;
        }
        if (ground < 46) {
            if (patch > .45) paint(column, ground, 2, GRAVEL);
            return;
        }

        // the climate is held still for the neighbours, so a gorge wall is judged from the river itself
        double east = height(seed, x + 3, z, climate) - was, south = height(seed, x, z + 3, climate) - was;
        double slope = Math.max(Math.abs(east), Math.abs(south)) / 3;
        double a = river(climate);
        if (a > .03 && a < .3) {
            double up = uplift(seed, x, z, climate), edge = valleyEdge(up);
            if (a < edge) slope = Math.max(slope, (up - 65) * RIDGE_SLOPE * 1.5 / (edge - .04));
        }

        double snow = 208 + 80 * t - 10 * humidity + 14 * (Noise.noise(seed + 21, x / 29.0, z / 29.0) - .5);
        if (t < .15 && ground > snow && slope < CLIFF + (ground - snow) / 60) {
            paint(column, ground, 3, SNOW);
            if (ground > snow + 40 && patch > .68) paint(column, ground, 2, ICE);
        } else if (slope >= CLIFF) {
            strata(seed, column, x, z, ground, (int) (slope * 4) + 3, t > .5 && humidity < 0);
        } else if (ground > 90 && slope > .25
                && height(seed, x + (east > 0 ? 8 : -8), z + (south > 0 ? 8 : -8), climate) - ground > 10) {
            // loose rock gathered under a cliff
            if (patch > .3) paint(column, ground, 2, GRAVEL);
        }
        wall(seed, column, x, z, climate, ground);
    }

    /** The face of a field's step: mud bricks under the grass, as far down as the ground beside it lies. */
    private static void wall(long seed, Terrain.Column column, int x, int z, Terrain.Climate climate, int ground) {
        if (!fieldAt(seed, x, z, climate, ground) || ground != (int) height(seed, x, z, climate)) return;
        int low = ground;
        for (int[] side : SIDES) low = Math.min(low, (int) height(seed, x + side[0], z + side[1], climate));
        if (ground - low >= 2) paint(column, ground - 1, Math.min(6, ground - low), MUD_BRICKS);
    }

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** At most one small pillar in each square of this side. */
    private static final int STAND = 34;

    /**
     * Small stone pillars in loose groups: a narrow shaft with a wider grassy cap, here and there on land and off
     * cliffed coasts.
     */
    private static void pillar(long seed, Terrain.Column column, int x, int z, Terrain.Climate climate) {
        if (climate.continents() < -.24) return;
        int cellX = Math.floorDiv(x, STAND), cellZ = Math.floorDiv(z, STAND);
        long h = Noise.mix(seed, cellX, cellZ, 74);
        if (Math.floorMod(h >>> 40, 100L) >= 12) return;
        // jittered, but never so far that its cap leaves the square
        int px = cellX * STAND + 7 + (int) Math.floorMod(h, STAND - 14L);
        int pz = cellZ * STAND + 7 + (int) Math.floorMod(h >>> 8, STAND - 14L);
        if (Noise.noise(seed + 74, px / 520.0, pz / 520.0) < .69) return;
        double radius = 2 + 2.2 * (h >>> 16 & 255) / 255.0;
        double d = Math.hypot(x - px, z - pz) + (Noise.noise(seed + 76, x / 3.0, z / 3.0) - .5) * 2.6;
        if (d >= radius + 2) return;
        int foot = (int) height(seed, px, pz, climate);
        if (foot > 170) return;
        // only on level ground: beside a drop it would stand as a needle
        for (int[] side : SIDES) {
            if (Math.abs((int) height(seed, px + side[0] * 7, pz + side[1] * 7, climate) - foot) > 5) return;
        }
        int top = Math.max(foot, Terrain.SEA) + 8 + (int) (h >>> 24 & 15);
        int minY = Terrain.Dim.OVERWORLD.minY;
        for (int y = d < radius ? Math.min(column.ground, top) : top - 3; y < top; y++) {
            if (y < column.ground) continue;
            double grain = Noise.noise(seed + 77, (x + y * 3) / 4.0, (z - y * 3) / 4.0);
            column.blocks[y - minY] = (byte) (y == top - 1 ? GRASS : y == top - 2 ? DIRT
                    : grain > .66 ? MOSS : grain < .34 ? ANDESITE : STONE);
        }
        column.ground = Math.max(column.ground, top);
    }

    /** Sand or gravel on beaches, river banks and the beds below them. */
    private static void shore(Terrain.Column column, Terrain.Climate climate, int ground, double patch) {
        boolean gravel = climate.temperature() < -.45 || climate.erosion() < -.2 || patch > .72
                || ground < 48;
        if (gravel) {
            paint(column, ground, 3, GRAVEL);
        } else {
            paint(column, ground, 5, SANDSTONE);
            paint(column, ground, 3, SAND);
        }
    }

    /** Level bands of rock, gently tilted, down the face of a cliff. */
    private static void strata(long seed, Terrain.Column column, int x, int z, int ground, int depth, boolean red) {
        double tilt = 9 * Noise.noise(seed + 23, x / 61.0, z / 61.0) + 24 * Noise.noise(seed + 24, x / 260.0, z / 260.0);
        int minY = Terrain.Dim.OVERWORLD.minY;
        int[] palette = red ? RED_ROCKS : ROCKS;
        for (int y = Math.max(minY, ground - depth); y < ground; y++) {
            int band = Math.floorDiv((int) (y + tilt), 3);
            column.blocks[y - minY] = (byte) (y < 24 ? DEEPSLATE
                    : palette[(int) Math.floorMod(Noise.mix(seed, band, 0, 25), (long) palette.length)]);
        }
    }

    private static void paint(Terrain.Column column, int ground, int depth, int material) {
        int minY = Terrain.Dim.OVERWORLD.minY;
        Terrain.fill(column.blocks, ground - depth - minY, ground - minY, material);
    }
}
