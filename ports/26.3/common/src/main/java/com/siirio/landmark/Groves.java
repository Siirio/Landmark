package com.siirio.landmark;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The shaped trees of the newer biomes: the windblown shore tree, the Kyonite birches, the lilac field's jacaranda
 * and the bonsai. Every random value is drawn before anything is clipped to the chunk.
 */
final class Groves {
    private Groves() {
    }

    /** A solid ball of wood about a point. */
    private static void ball(Canvas c, double x, double y, double z, double r, BlockState state) {
        int cx = (int) Math.round(x), cy = (int) Math.round(y), cz = (int) Math.round(z), k = (int) Math.ceil(r);
        if (c.misses(cx, cz, k)) return;
        for (int dx = -k; dx <= k; dx++) {
            for (int dy = -k; dy <= k; dy++) {
                for (int dz = -k; dz <= k; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= r * r + .3) c.log(cx + dx, cy + dy, cz + dz, state);
                }
            }
        }
    }

    /** A thick smooth limb along the curve through the control points {u,h,v}, turned by the tree's facing. */
    static void limb(Canvas c, int x, int y, int z, int f, double r0, double r1, BlockState state, double[][] p) {
        int steps = 120;
        int lastX = 0, lastY = 0, lastZ = 0;
        double[][] q = new double[p.length][3];
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            for (int j = 0; j < p.length; j++) System.arraycopy(p[j], 0, q[j], 0, 3);
            for (int n = p.length - 1; n > 0; n--) {
                for (int j = 0; j < n; j++) {
                    for (int k = 0; k < 3; k++) q[j][k] += (q[j + 1][k] - q[j][k]) * t;
                }
            }
            int[] w = turn(f, q[0][0], q[0][2]);
            double r = r0 + (r1 - r0) * t;
            int px = x + w[0], py = y + (int) Math.round(q[0][1]), pz = z + w[1];
            // the same block twice in a row adds nothing
            if (i > 0 && i < steps && px == lastX && py == lastY && pz == lastZ) continue;
            if (r >= .8) ball(c, px, py, pz, r, state);
            else if (i > 0) c.line(0, 0, 0, lastX, lastY, lastZ, px, py, pz, state);
            lastX = px;
            lastY = py;
            lastZ = pz;
        }
    }

    /** {u,v} turned to one of the four facings: u points to +x, +z, -x or -z. */
    static int[] turn(int f, double u, double v) {
        int a = (int) Math.round(u), b = (int) Math.round(v);
        return f == 0 ? new int[]{a, b} : f == 1 ? new int[]{-b, a} : f == 2 ? new int[]{-a, -b} : new int[]{b, -a};
    }

    /** Leans toward the nearest water: big ones at its edge, smaller ones fading out further back. */
    /** The sway shapes by size: large at the water's edge, small further back. They lean toward +x. */
    private static final int[][] SHORE = {{0, 1, 4}, {2, 5, 6}, {3, 7, 8}};

    private static void sway(Canvas c, int x, int y, int z, int[] shapes, int facing) {
        Templates.place(c, "sway", shapes[c.random.nextInt(shapes.length)], x, y, z, facing, c.random.nextBoolean());
    }

    static final Trees.Species SWAY = (c, x, y, z) -> {
        double chance = c.random.nextDouble();
        int size = c.random.nextInt(3);
        int away = 100, facing = -1;
        for (int f = 0; f < 4; f++) {
            int[] step = turn(f, 1, 0);
            for (int d = 4; d < away && d <= 96; d += 4) {
                if (Columns.ground(c.terrain, x + step[0] * d, z + step[1] * d) <= Terrain.SEA) {
                    away = d;
                    facing = f;
                }
            }
        }
        if (facing < 0) return;
        if (away <= 8) {
            // .92 at most: a larger crown would reach past what a chunk draws
            if (chance < .35) sway(c, x, y + 1, z, SHORE[size], facing);
        } else if (chance < .6) {
            sway(c, x, y + 1, z, SHORE[size], facing);
        }
    };

    static final Trees.Species SHORE_ROCK = (c, x, y, z) -> {
        int r = 2 + c.random.nextInt(4);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = 0; dy < r; dy++) {
                    if (dx * dx + dz * dz + dy * dy * 2.5 > r * r) continue;
                    c.log(x + dx, y + dy, z + dz, (Noise.hash(33L, (x + dx) * 7 + dy, z + dz) < .65 ? Blocks.STONE
                            : Blocks.ANDESITE).defaultBlockState());
                }
            }
        }
    };

    // ---- Kyonite ----

    /** The rock hill under the great frost tree: stone steps, calcite spurs, moss and a frozen fall. */
    private static void mound(Canvas c, int x, int y, int z) {
        for (int dx = -15; dx <= 15; dx++) {
            for (int dz = -15; dz <= 15; dz++) {
                if (c.misses(x + dx, z + dz, 0)) continue;
                double d = Math.hypot(dx, dz * 1.15) / (13 + 3 * Noise.noise(7L, dx / 5.0, dz / 5.0));
                if (d >= 1) continue;
                int h = (int) Math.round(8 * Math.pow(1 - d, .6));
                double spur = Noise.noise(11L, dx / 2.4, dz / 2.4);
                if (spur > .66 && d > .3) h += 3;
                boolean fall = Math.abs(dx + 2) <= 1 && dz > 2;
                // laid over the slope: its own height at the middle, running out onto the ground at the rim
                int ground = Columns.ground(c.terrain, x + dx, z + dz);
                int base = ground + (int) Math.round((y - ground) * Math.max(0, 1 - d));
                for (int i = Math.min(ground, base) - 2 - base; i <= h; i++) {
                    c.log(x + dx, base + i, z + dz, (fall && i >= h - 1 ? (dx == -2 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE)
                            : spur > .66 ? Blocks.CALCITE : i == h && Noise.hash(3L, dx, dz) < .5 ? Blocks.MOSS_BLOCK
                            : Noise.hash(5L, dx * 31 + i, dz) < .7 ? Blocks.STONE : Blocks.ANDESITE).defaultBlockState());
                }
            }
        }
    }

    static final Trees.Species FROST_SMALL = Templates.species("frost_small");

    static final Trees.Species FROST_GREAT = (c, x, y, z) -> {
        mound(c, x, y + 1, z);
        // the tree stands on the hill's top
        Templates.grow(c, "frost_great", x, y + 9, z);
    };

    // ---- the lilac field ----

    /** The great lilac tree, with its petals fallen on the grass. */
    static final Trees.Species JACARANDA = (c, x, ground, z) -> {
        int y = ground + 1;
        Templates.grow(c, "jacaranda", x, y, z);
        // fallen petals under the crown
        for (int px = Math.max(c.minX, x - 19); px <= Math.min(c.minX + 15, x + 19); px++) {
            for (int pz = Math.max(c.minZ, z - 19); pz <= Math.min(c.minZ + 15, z + 19); pz++) {
                if (Math.hypot(px - x, pz - z) >= 20 || Noise.hash(c.seed ^ 0x1AC, px, pz) >= .22) continue;
                long h = Noise.mix(c.seed, px, pz, 41);
                c.onGrass(px, y, pz, Blocks.PINK_PETALS.defaultBlockState()
                        .setValue(PinkPetalsBlock.AMOUNT, 1 + (int) (h & 3))
                        .setValue(PinkPetalsBlock.FACING, Direction.from2DDataValue((int) (h >>> 2 & 3))));
            }
        }
    };
}
