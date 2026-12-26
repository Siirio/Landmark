package com.siirio.landmark;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The trees and bushes of the landforms. Scenes carry no vegetation; bake.mjs writes an anchor where the
 * preview drew a plant, and a whole tree is grown there on the final ground. No support, no tree. Every shape
 * is uneven, and every clump of leaves sits on wood.
 */
final class Plants {
    private Plants() {
    }

    /** A plant rooted on the scene's voxel x,y,z. */
    private record Anchor(int x, int y, int z, String kind, int size, String leaf) {
        /** How far from the root anything may be drawn. */
        int reach() {
            return switch (kind) {
                case "bush" -> 4;
                case "oak" -> 9;
                case "old" -> 24;
                case "great" -> size + 16;
                default -> 80;
            };
        }
    }

    private static final Map<String, List<Anchor>> ANCHORS = read();
    private static final int WIDEST = 80;

    private static Map<String, List<Anchor>> read() {
        InputStream in = Plants.class.getResourceAsStream("/data/landmark/scenes/plants.json");
        if (in == null) throw new IllegalStateException("Missing scene file plants.json");
        try (in) {
            Map<String, List<Anchor>> out = new HashMap<>();
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet().forEach(scene -> {
                List<Anchor> list = new ArrayList<>();
                scene.getValue().getAsJsonArray().forEach(e -> {
                    JsonArray a = e.getAsJsonArray();
                    list.add(new Anchor(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(),
                            a.get(3).getAsString(), a.get(4).getAsInt(), a.get(5).getAsString()));
                });
                out.put(scene.getKey(), List.copyOf(list));
            });
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Draws this chunk's share of every landform plant that reaches into it. */
    static void draw(Canvas c, RandomState random) {
        TerrainFunction function = TerrainFunction.of(random.router());
        long seed = function.terrain().seed;
        int cell = Landforms.CELL;
        // a landform stays inside its cell, so only the cells a crown could reach from hold plants for this chunk
        for (int i = Math.floorDiv(c.minX - WIDEST, cell); i <= Math.floorDiv(c.minX + 15 + WIDEST, cell); i++) {
            for (int j = Math.floorDiv(c.minZ - WIDEST, cell); j <= Math.floorDiv(c.minZ + 15 + WIDEST, cell); j++) {
                Landforms.Frame frame = Landforms.frame(seed, i * cell, j * cell, function);
                if (frame != null) landform(c, random, frame);
            }
        }
    }

    private static void landform(Canvas c, RandomState random, Landforms.Frame frame) {
        Terrain.Site site = frame.site();
        List<Anchor> anchors = ANCHORS.getOrDefault(site.id(), List.of());
        for (Anchor a : anchors) {
            // the inverse of Site.localX and localZ
            int lx = a.x() - Scene.N / 2;
            int lz = a.z() - Scene.N / 2;
            int turn = site.turn();
            int dx = switch (turn & 3) {
                case 0 -> lx;
                case 1 -> -lz;
                case 2 -> -lx;
                default -> lz;
            };
            int dz = switch (turn & 3) {
                case 0 -> lz;
                case 1 -> lx;
                case 2 -> -lz;
                default -> -lx;
            };
            if ((turn & 4) != 0) dx = -dx;
            int x = site.centreX() + dx, z = site.centreZ() + dz;
            if (c.misses(x, z, a.reach())) continue;
            int ground = support(random, frame, a, x, z);
            if (ground == Integer.MIN_VALUE) continue;
            c.random = new Random(Noise.mix(c.seed, x, z, 71));
            c.dye = null;
            grow(c, a, x, ground, z, turn);
        }
    }

    /** The height of the block the plant stands on in the finished world, or MIN_VALUE where nothing holds it. */
    private static int support(RandomState random, Landforms.Frame frame, Anchor a, int x, int z) {
        int found = Landforms.SCENE_Y + frame.lift() + a.y();
        Terrain.Column own = Columns.column(random, x, z);
        // the scene's floor gave way to natural ground, so a plant drawn there stands on whatever that became
        if (own.bottom == Integer.MAX_VALUE && own.ground > Terrain.SEA) found = own.ground - 1;
        if (!stands(Columns.column(random, x, z), found)) return Integer.MIN_VALUE;
        // ground on all four sides, so no crown hangs from an edge
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            Terrain.Column side = Columns.column(random, x + d[0], z + d[1]);
            if (!solid(side, found) && !solid(side, found - 1) && !solid(side, found - 2)) return Integer.MIN_VALUE;
        }
        return found;
    }

    private static boolean solid(Terrain.Column column, int y) {
        int i = y - Terrain.Dim.OVERWORLD.minY;
        return i >= 0 && i < column.blocks.length && column.blocks[i] != Terrain.AIR && !Terrain.liquid(column.blocks[i]);
    }

    /** Solid at y with air above. */
    private static boolean stands(Terrain.Column column, int y) {
        int above = y + 1 - Terrain.Dim.OVERWORLD.minY;
        return solid(column, y) && above < column.blocks.length && column.blocks[above] == Terrain.AIR;
    }

    private static void grow(Canvas c, Anchor a, int x, int y, int z, int turn) {
        BlockState leaf = c.foliage(switch (a.leaf()) {
            case "spruce" -> Leaf.SPRUCE;
            case "jungle" -> Leaf.JUNGLE;
            case "acacia" -> Leaf.ACACIA;
            case "cherry" -> Leaf.CHERRY;
            case "autumn", "gold" -> Leaf.AUTUMN;
            default -> Leaf.OAK;
        });
        BlockState oak = Blocks.OAK_LOG.defaultBlockState(), dark = Blocks.DARK_OAK_LOG.defaultBlockState();
        switch (a.kind()) {
            case "bush" -> bush(c, x, y, z, oak, leaf);
            case "oak" -> oak(c, x, y, z, Math.min(6, 2 + a.size() / 2), oak, leaf);
            case "old" -> broad(c, x, y, z, Math.max(9, a.size()), dark, leaf);
            case "great", "sentinel" -> broad(c, x, y, z, a.size(), dark, leaf);
            case "hall" -> hall(c, x, y, z, a.size(), turn, dark, leaf);
            case "crawler" -> crawler(c, x, y, z, a.size(), turn, dark, leaf);
            default -> throw new IllegalStateException("Unknown plant " + a.kind());
        }
    }

    private static int pick(Canvas c, int low, int high) {
        return low + c.random.nextInt(high - low + 1);
    }

    /** A lumpy mass of leaves about x,y,z: its radius swells and dips with direction, so it stays one piece. */
    private static void clump(Canvas c, double x, double y, double z, double wide, double high, BlockState leaf) {
        long s = c.random.nextLong();
        int cx = (int) Math.round(x), cy = (int) Math.round(y), cz = (int) Math.round(z);
        int rx = (int) Math.ceil(wide * 1.3), ry = (int) Math.ceil(high * 1.3);
        if (c.misses(cx, cz, rx)) return;
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dz = -rx; dz <= rx; dz++) {
                double around = Math.atan2(dz, dx);
                for (int dy = -ry; dy <= ry; dy++) {
                    double d = Math.sqrt((dx * dx + dz * dz) / (wide * wide) + dy * dy / (high * high));
                    double swell = 1 + (Noise.noise(s, Math.cos(around) * 1.6 + 7 + dy * .35, Math.sin(around) * 1.6 + 13) - .5) * .7;
                    // a flatter underside
                    if (d <= swell && !(dy < 0 && -dy > high * .7)) c.leaf(cx + dx, cy + dy, cz + dz, leaf);
                }
            }
        }
    }

    private static void bush(Canvas c, int x, int y, int z, BlockState wood, BlockState leaf) {
        c.log(x, y + 1, z, wood);
        clump(c, x, y + 1, z, c.range(1.3, 2.1), c.range(1.1, 1.7), leaf);
        clump(c, x + pick(c, -1, 1), y + 1, z + pick(c, -1, 1), c.range(.9, 1.4), 1, leaf);
    }

    /** A crooked trunk with two or three unequal boughs, each with its own tuft under a lopsided head. */
    private static void oak(Canvas c, int x, int y, int z, int height, BlockState wood, BlockState leaf) {
        int h = height + pick(c, 0, 2);
        int[][] at = c.stem(x, y + 1, z, h, 0, 0, 1, wood);
        double a = c.range(0, Math.PI * 2);
        for (int i = pick(c, 2, 3); i > 0; i--, a += c.range(1.8, 2.8)) {
            int from = Math.max(1, h - pick(c, 1, 3));
            int[] t = c.bough(x + at[from][0], y + 1, z + at[from][1], a, c.range(1.8, 3.4), from, from + pick(c, 1, 2), wood);
            clump(c, t[0], t[1], t[2], c.range(1.7, 2.5), c.range(1.3, 1.8), leaf);
        }
        clump(c, x + at[h][0] + c.range(-.7, .7), y + h + 2, z + at[h][1] + c.range(-.7, .7), c.range(2.2, 3), c.range(1.7, 2.3), leaf);
    }

    private static void ball(Canvas c, double x, double y, double z, double r, BlockState wood) {
        int cx = (int) Math.round(x), cy = (int) Math.round(y), cz = (int) Math.round(z), reach = (int) Math.ceil(r);
        if (c.misses(cx, cz, reach)) return;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= r * r + .3) c.log(cx + dx, cy + dy, cz + dz, wood);
                }
            }
        }
    }

    /** A knotted limb along the curve p0-p1-p2-p3, thinning from r0 to r1; it never breaks into pieces. */
    private static void limb(Canvas c, double[] p0, double[] p1, double[] p2, double[] p3, double r0, double r1, BlockState wood) {
        long s = c.random.nextLong();
        double length = 0;
        double[][] p = {p0, p1, p2, p3};
        for (int i = 0; i < 3; i++) {
            length += Math.sqrt(Math.pow(p[i + 1][0] - p[i][0], 2) + Math.pow(p[i + 1][1] - p[i][1], 2) + Math.pow(p[i + 1][2] - p[i][2], 2));
        }
        int steps = Math.max(8, (int) Math.ceil(length * 1.3));
        double kink = .8 + Math.min(r0, 6) * .3;
        double[] at = new double[3];
        int lastX = (int) Math.round(p0[0]), lastY = (int) Math.round(p0[1]), lastZ = (int) Math.round(p0[2]);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps, u = 1 - t, ease = Math.min(1, Math.min(t * 4, u * 5 + .1));
            for (int k = 0; k < 3; k++) {
                at[k] = u * u * u * p0[k] + 3 * u * u * t * p1[k] + 3 * u * t * t * p2[k] + t * t * t * p3[k]
                        + (Noise.noise(s, t * length / 9, k * 7.3) - .5) * 2 * kink * ease * (k == 1 ? .5 : 1);
            }
            int bx = (int) Math.round(at[0]), by = (int) Math.round(at[1]), bz = (int) Math.round(at[2]);
            // face to face with the block before, so a slanting twig never breaks into dots
            c.line(0, 0, 0, lastX, lastY, lastZ, bx, by, bz, wood);
            lastX = bx;
            lastY = by;
            lastZ = bz;
            double r = (r0 + (r1 - r0) * t) * (.8 + Noise.noise(s, t * length / 7, 31) * .4);
            if (r >= 1) ball(c, at[0], at[1], at[2], r, wood);
        }
        c.line(0, 0, 0, lastX, lastY, lastZ, (int) Math.round(p3[0]), (int) Math.round(p3[1]), (int) Math.round(p3[2]), wood);
    }

    /** A crown of several flat tufts of different sizes about the tip of a limb. */
    private static void tufts(Canvas c, double[] tip, double r, BlockState leaf) {
        clump(c, tip[0], tip[1] + 1, tip[2], r * .65, Math.max(1.6, r * .36), leaf);
        double a = c.range(0, Math.PI * 2);
        for (int i = pick(c, 3, 5); i > 0; i--, a += c.range(1.2, 2.4)) {
            double d = r * c.range(.3, .65), size = r * c.range(.32, .52);
            clump(c, tip[0] + Math.cos(a) * d, tip[1] + c.range(-r * .15, r * .2), tip[2] + Math.sin(a) * d,
                    size, Math.max(1.3, size * .55), leaf);
        }
    }

    private static double[] p(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    /** A wide old tree of about {@code size} blocks: crooked trunk, limbs of unequal length, ragged crown. */
    private static void broad(Canvas c, int x, int y, int z, int size, BlockState wood, BlockState leaf) {
        double s = size, girth = Math.max(1.1, s * .09);
        double[] foot = p(x, y, z), top = p(x + c.range(-.15, .15) * s, y + s * .5, z + c.range(-.15, .15) * s);
        limb(c, foot, p(x - s * .12, y + s * .16, z + s * .08), p(x + s * .14, y + s * .34, z - s * .1), top, girth * 1.5, girth, wood);
        double a = c.range(0, Math.PI * 2);
        for (int i = pick(c, 4, 6); i > 0; i--, a += c.range(1, 1.7)) {
            double out = s * c.range(.35, .75), up = s * c.range(.12, .45);
            double[] end = p(top[0] + Math.cos(a) * out, top[1] + up, top[2] + Math.sin(a) * out);
            limb(c, top, p(top[0] + Math.cos(a + .7) * out * .45, top[1] + up * .3, top[2] + Math.sin(a + .7) * out * .45),
                    p(end[0], end[1] - up * .5, end[2]), end, Math.max(.9, girth * .7), .6, wood);
            tufts(c, end, Math.max(2.4, s * c.range(.2, .34)), leaf);
        }
        double[] head = p(top[0] + c.range(-2, 2), top[1] + s * .35, top[2] + c.range(-2, 2));
        limb(c, top, p(top[0], top[1] + s * .1, top[2]), p(head[0], head[1] - s * .12, head[2]), head, girth, .6, wood);
        tufts(c, head, Math.max(2.8, s * .3), leaf);
    }

    /** A point of the preview's scene relative to the root, turned the way the landform is. */
    private static double[] turned(int x, int y, int z, int turn, double dx, double dy, double dz) {
        if ((turn & 4) != 0) {
            return switch (turn & 3) {
                case 0 -> p(x - dx, y + dy, z + dz);
                case 1 -> p(x + dz, y + dy, z + dx);
                case 2 -> p(x + dx, y + dy, z - dz);
                default -> p(x - dz, y + dy, z - dx);
            };
        }
        return switch (turn & 3) {
            case 0 -> p(x + dx, y + dy, z + dz);
            case 1 -> p(x - dz, y + dy, z + dx);
            case 2 -> p(x - dx, y + dy, z - dz);
            default -> p(x + dz, y + dy, z - dx);
        };
    }

    /** The tree hall's great tree: braided strands rising from the knoll into seven limbs, all of wood. */
    private static void hall(Canvas c, int x, int y, int z, int rise, int turn, BlockState wood, BlockState leaf) {
        // the fork lies 10 west and 2 north of the root
        double[] fork = turned(x, y, z, turn, -10, rise, -2);
        for (int k = 0; k < 6; k++) {
            double a = k * 1.05 + c.range(-.3, .3), ox = Math.cos(a) * 8, oz = Math.sin(a) * 8;
            limb(c, turned(x, y, z, turn, 6 + ox, 0, 2 + oz), turned(x, y, z, turn, -4 - oz, rise * .33, -8 + ox),
                    turned(x, y, z, turn, -20 + ox * .6, rise * .7, -2 + oz * .6),
                    p(fork[0] + Math.cos(a + 2) * 1.5, fork[1], fork[2] + Math.sin(a + 2) * 1.5), c.range(4.2, 5.4), c.range(2.6, 3.4), wood);
        }
        // {dx, dy, dz, crown radius} from the fork, drawn in toward the trunk so the crown stays inside the walls
        int[][] limbs = {{-24, 18, 0, 16}, {0, 36, -2, 21}, {15, 24, 3, 15}, {-6, 14, 16, 13}, {9, 46, -1, 15}, {-20, 42, -5, 12}, {17, 42, -3, 11}};
        for (int[] l : limbs) {
            double[] end = turned((int) fork[0], (int) fork[1], (int) fork[2], turn, l[0], l[1], l[2]);
            double[] mid = turned((int) fork[0], (int) fork[1], (int) fork[2], turn, l[0] * .1, l[1] * .8, l[2] * .1);
            limb(c, p(fork[0], fork[1] - 6, fork[2]), mid, p((mid[0] + end[0]) / 2, end[1] - 6, (mid[2] + end[2]) / 2), end, 3.6, 1.3, wood);
            double a = c.range(0, Math.PI * 2);
            for (int i = 0; i < 2; i++, a += c.range(2, 3.6)) {
                double[] tip = p(end[0] + Math.cos(a) * l[3] * .55, end[1] + c.range(2, 8), end[2] + Math.sin(a) * l[3] * .55);
                limb(c, mid, end, p(tip[0], tip[1] - 4, tip[2]), tip, 1.6, .6, wood);
                tufts(c, tip, l[3] * .5, leaf);
            }
            tufts(c, p(end[0], end[1] + 3, end[2]), l[3] * .65, leaf);
        }
    }

    /** The little tree crawling crookedly out of the roots toward the meadow. */
    private static void crawler(Canvas c, int x, int y, int z, int rise, int turn, BlockState wood, BlockState leaf) {
        double[] bend = turned(x, y, z, turn, -12, rise * .8, 8);
        limb(c, p(x, y, z), turned(x, y, z, turn, -30, rise * .25, 22), turned(x, y, z, turn, -12, rise, 8),
                turned(x, y, z, turn, -34, rise * 1.1, 22), 4.5, 2.2, wood);
        int[][] limbs = {{-44, 8, 20, 11}, {-22, 12, 11, 9}, {-34, 4, 6, 8}, {-52, 0, 22, 8}};
        for (int[] l : limbs) {
            double[] end = turned(x, y, z, turn, l[0], rise + l[1], l[2]);
            limb(c, turned(x, y, z, turn, -34, rise * 1.1, 22), p((bend[0] + end[0]) / 2, end[1] - 5, (bend[2] + end[2]) / 2),
                    p(end[0], end[1] - 3, end[2]), end, 2, .7, wood);
            tufts(c, end, l[3], leaf);
        }
    }
}
