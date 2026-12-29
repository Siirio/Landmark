package com.siirio.landmark;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * The approved tree shapes, block for block as the preview page draws them (data/landmark/trees.bin, written by the
 * page's builder). A tree is one of these, turned one of four ways and perhaps mirrored.
 */
final class Templates {
    /** x, y above the first air block, z and the palette index of every block, lowest first. */
    private record Shape(String[] palette, byte[] x, short[] y, byte[] z, byte[] block, int reach,
                         byte[] distance, Direction.Axis[] axis) {
    }

    private static final Map<String, Shape[]> SPECIES = new HashMap<>();
    /** How far from its root the widest tree reaches. */
    static final int REACH;

    static {
        int widest = 0;
        for (String file : new String[]{"/data/landmark/trees.bin", "/data/landmark/mod_trees.bin"}) {
            try (InputStream raw = Templates.class.getResourceAsStream(file);
                 DataInputStream in = new DataInputStream(new GZIPInputStream(raw))) {
                for (int species = in.readInt(); species > 0; species--) {
                    String name = in.readUTF();
                    Shape[] shapes = new Shape[in.readUnsignedShort()];
                    for (int i = 0; i < shapes.length; i++) {
                        String[] palette = new String[in.readUnsignedByte()];
                        for (int k = 0; k < palette.length; k++) palette[k] = in.readUTF();
                        int count = in.readInt(), reach = 0;
                        byte[] x = new byte[count], z = new byte[count], block = new byte[count];
                        short[] y = new short[count];
                        for (int k = 0; k < count; k++) {
                            x[k] = in.readByte();
                            y[k] = in.readShort();
                            z[k] = in.readByte();
                            block[k] = in.readByte();
                            reach = Math.max(reach, Math.max(Math.abs(x[k]), Math.abs(z[k])));
                        }
                        palette = limbs(palette, x, y, z, block);
                        byte[] distance = reachLeaves(x, y, z, block, palette);
                        shapes[i] = new Shape(palette, x, y, z, block, reach, distance, axes(palette, x, y, z, block));
                        widest = Math.max(widest, reach);
                    }
                    SPECIES.put(name, shapes);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        Shape[] umbrellas = new Shape[12];
        for (int i = 0; i < umbrellas.length; i++) {
            umbrellas[i] = built(UmbrellaSpruce.shape(i));
            widest = Math.max(widest, umbrellas[i].reach());
        }
        SPECIES.put("umbrella_spruce", umbrellas);
        REACH = widest;
    }

    private Templates() {
    }

    /** A shape grown in code, packed like the ones read from trees.bin. */
    private static Shape built(java.util.List<Map.Entry<int[], String>> blocks) {
        String[] palette = blocks.stream().map(Map.Entry::getValue).distinct().toArray(String[]::new);
        int count = blocks.size(), reach = 0;
        byte[] x = new byte[count], z = new byte[count], block = new byte[count];
        short[] y = new short[count];
        java.util.List<String> names = java.util.Arrays.asList(palette);
        for (int i = 0; i < count; i++) {
            int[] at = blocks.get(i).getKey();
            x[i] = (byte) at[0];
            y[i] = (short) at[1];
            z[i] = (byte) at[2];
            block[i] = (byte) names.indexOf(blocks.get(i).getValue());
            reach = Math.max(reach, Math.max(Math.abs(at[0]), Math.abs(at[2])));
        }
        palette = limbs(palette, x, y, z, block);
        byte[] distance = reachLeaves(x, y, z, block, palette);
        return new Shape(palette, x, y, z, block, reach, distance, axes(palette, x, y, z, block));
    }

    /**
     * Vanilla rots a leaf seven or more steps from a log, so where a crown or frond runs further than that, a thin
     * limb of wall blocks is laid inside it. Never whole logs: they turned fronds into lumps of bare wood. Rewrites
     * {@code block} and returns the palette with the limb pieces added.
     */
    private static String[] limbs(String[] palette, byte[] x, short[] y, byte[] z, byte[] block) {
        String wood = null;
        for (String name : palette) {
            if (name.endsWith("_wood")) {
                wood = name;
                break;
            }
        }
        if (wood == null) return palette;
        Set<Integer> limb = new java.util.LinkedHashSet<>();
        int[] distance = new int[block.length], parent = new int[block.length], queue = new int[block.length];
        while (true) {
            int farthest = measure(x, y, z, block, palette, limb, distance, parent, queue);
            if (farthest < 0 || distance[farthest] < LeavesBlock.DECAY_DISTANCE) break;
            // towards the farthest leaf, stopping short so that leaves still cover the limb's end
            for (int i = farthest, d = distance[farthest]; d > 0; i = parent[i], d--) {
                if (d <= distance[farthest] - 3) limb.add(i);
            }
        }
        if (limb.isEmpty()) return palette;
        Set<Integer> solid = new HashSet<>();
        for (int i = 0; i < block.length; i++) {
            if (limb.contains(i) || log(palette[block[i] & 255])) solid.add(at(x[i], y[i], z[i]));
        }
        java.util.List<String> names = new java.util.ArrayList<>(Arrays.asList(palette));
        for (int i : limb) {
            StringBuilder name = new StringBuilder(wood).append("_wall[up=true");
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (solid.contains(at(x[i] + side.getStepX(), y[i], z[i] + side.getStepZ()))) {
                    name.append(',').append(side.getName()).append("=low");
                }
            }
            String state = name.append(']').toString();
            if (!names.contains(state)) names.add(state);
            block[i] = (byte) names.indexOf(state);
        }
        return names.toArray(String[]::new);
    }

    /** Fills {@code distance} and {@code parent} from every log and limb; returns the farthest leaf, or -1. */
    private static int measure(byte[] x, short[] y, byte[] z, byte[] block, String[] palette, Set<Integer> limb,
                               int[] distance, int[] parent, int[] queue) {
        Map<Integer, Integer> leaves = new HashMap<>();
        int head = 0, tail = 0, farthest = -1;
        Arrays.fill(distance, 0);
        for (int i = 0; i < block.length; i++) {
            String name = palette[block[i] & 255];
            if (limb.contains(i) || log(name)) queue[tail++] = i;
            else if (name.startsWith("L:") || name.startsWith("F:")) leaves.put(at(x[i], y[i], z[i]), i);
        }
        while (head < tail) {
            int i = queue[head++];
            for (Direction direction : Direction.values()) {
                Integer next = leaves.remove(at(x[i] + direction.getStepX(), y[i] + direction.getStepY(),
                        z[i] + direction.getStepZ()));
                if (next == null) continue;
                distance[next] = distance[i] + 1;
                parent[next] = i;
                queue[tail++] = next;
                if (farthest < 0 || distance[next] > distance[farthest]) farthest = next;
            }
        }
        return farthest;
    }

    /** Each leaf's steps to the nearest log, as vanilla counts them; 0 where no log reaches it. */
    private static byte[] reachLeaves(byte[] x, short[] y, byte[] z, byte[] block, String[] palette) {
        int[] distance = new int[block.length];
        measure(x, y, z, block, palette, Set.of(), distance, new int[block.length], new int[block.length]);
        byte[] out = new byte[block.length];
        for (int i = 0; i < out.length; i++) out[i] = (byte) distance[i];
        return out;
    }

    /** Whole or shaped wood: all of it is in #logs, so leaves hang on it. */
    private static boolean log(String name) {
        return name.endsWith("_wood") || name.indexOf('[') >= 0 && !name.startsWith("mushroom_stem");
    }

    /** The way each log lies: upright where logs stand above or below it, else along its neighbours. */
    private static Direction.Axis[] axes(String[] palette, byte[] x, short[] y, byte[] z, byte[] block) {
        Set<Integer> logs = new HashSet<>();
        for (int i = 0; i < block.length; i++) if (log(palette[block[i] & 255])) logs.add(at(x[i], y[i], z[i]));
        Direction.Axis[] axis = new Direction.Axis[block.length];
        for (int i = 0; i < block.length; i++) {
            if (logs.contains(at(x[i], y[i] - 1, z[i])) || logs.contains(at(x[i], y[i] + 1, z[i]))) axis[i] = Direction.Axis.Y;
            else if (logs.contains(at(x[i] - 1, y[i], z[i])) || logs.contains(at(x[i] + 1, y[i], z[i]))) axis[i] = Direction.Axis.X;
            else if (logs.contains(at(x[i], y[i], z[i] - 1)) || logs.contains(at(x[i], y[i], z[i] + 1))) axis[i] = Direction.Axis.Z;
            else axis[i] = Direction.Axis.Y;
        }
        return axis;
    }

    private static int at(int x, int y, int z) {
        return (x + 512) << 20 | (y + 512) << 10 | (z + 512);
    }

    /** The state a leaf is placed with: a natural one, so it falls with its trunk. */
    private static BlockState natural(BlockState state, int distance) {
        if (distance == 0 || !(state.getBlock() instanceof LeavesBlock)) return state;
        return state.setValue(LeavesBlock.PERSISTENT, false).setValue(LeavesBlock.DISTANCE, distance);
    }

    /** A species whose trunk base is y, as the forest feature calls it: the shape starts one block above. */
    static Trees.Species species(String name) {
        if (!SPECIES.containsKey(name)) throw new IllegalStateException("No tree templates for " + name);
        return (c, x, y, z) -> grow(c, name, x, y + 1, z);
    }

    /** Draws one of the species' shapes on the first air block y. A dyed biome keeps to five of them. */
    static void grow(Canvas c, String name, int x, int y, int z) {
        int count = SPECIES.get(name).length;
        int shape = c.look < 0 ? c.random.nextInt(count) : (c.look + c.random.nextInt(5)) % count;
        place(c, name, shape, x, y, z, c.random.nextInt(4), c.random.nextBoolean());
    }

    static void place(Canvas c, String name, int index, int x, int y, int z, int turn, boolean mirror) {
        place(c, name, index, x, y, z, turn, mirror, true);
    }

    /** As {@link #place}, on ground the caller built itself, which the terrain does not know of. */
    static void placeOnBuilt(Canvas c, String name, int index, int x, int y, int z, int turn, boolean mirror) {
        place(c, name, index, x, y, z, turn, mirror, false);
    }

    private static void place(Canvas c, String name, int index, int x, int y, int z, int turn, boolean mirror,
                              boolean onTerrain) {
        Shape[] shapes = SPECIES.get(name);
        Shape shape = shapes[index % shapes.length];
        if (c.misses(x, z, shape.reach())) return;
        if (onTerrain && c.terrain != null && !supported(c, shape, x, y, z, turn, mirror)) return;
        BlockState[] states = new BlockState[shape.palette().length];
        for (int i = 0; i < states.length; i++) states[i] = state(c, shape.palette()[i]);
        for (int i = 0; i < shape.block().length; i++) {
            int[] at = Groves.turn(turn, shape.x()[i], mirror ? -shape.z()[i] : shape.z()[i]);
            int px = x + at[0], py = y + shape.y()[i], pz = z + at[1];
            String block = shape.palette()[shape.block()[i]];
            if (block.startsWith("cave_vines")) {
                c.vineStrand(px, py, pz, !block.startsWith("cave_vines_plant"), block.endsWith("*"));
            } else if (block.startsWith("L:") || block.startsWith("F:") || block.equals("snow")) {
                c.leaf(px, py, pz, natural(states[shape.block()[i]], shape.distance()[i]));
            } else if (block.indexOf('[') >= 0) {
                c.log(px, py, pz, turned(states[shape.block()[i]], turn, mirror));
            } else {
                Direction.Axis axis = shape.axis()[i];
                if ((turn & 1) != 0 && axis != Direction.Axis.Y) axis = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
                c.log(px, py, pz, Canvas.along(states[shape.block()[i]], axis));
                if (shape.y()[i] == 0) c.foot(px, py, pz, Canvas.along(states[shape.block()[i]], Direction.Axis.Y));
            }
        }
    }

    /** Whether the ground comes near enough under every part of the foot; the same answer in every chunk. */
    private static boolean supported(Canvas c, Shape shape, int x, int y, int z, int turn, boolean mirror) {
        for (int i = 0; i < shape.block().length && shape.y()[i] <= 0; i++) {
            int[] at = Groves.turn(turn, shape.x()[i], mirror ? -shape.z()[i] : shape.z()[i]);
            if (Columns.ground(c.terrain, x + at[0], z + at[1]) < y - Canvas.DEEPEST) return false;
        }
        return true;
    }

    /** A shaped block turned and mirrored with its tree. */
    private static BlockState turned(BlockState state, int turn, boolean mirror) {
        if (mirror) {
            // vanilla's stair mirroring leaves the corners of east and west facing stairs on the wrong hand
            // trapdoors share the stairs' facing property, so ask for the shape
            if (state.hasProperty(StairBlock.SHAPE)) {
                Direction facing = state.getValue(StairBlock.FACING);
                if (facing.getAxis() == Direction.Axis.Z) state = state.setValue(StairBlock.FACING, facing.getOpposite());
                state = state.setValue(StairBlock.SHAPE, switch (state.getValue(StairBlock.SHAPE)) {
                    case INNER_LEFT -> StairsShape.INNER_RIGHT;
                    case INNER_RIGHT -> StairsShape.INNER_LEFT;
                    case OUTER_LEFT -> StairsShape.OUTER_RIGHT;
                    case OUTER_RIGHT -> StairsShape.OUTER_LEFT;
                    default -> StairsShape.STRAIGHT;
                });
            } else {
                state = state.mirror(Mirror.LEFT_RIGHT);
            }
        }
        return state.rotate(switch (turn) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        });
    }

    /** L: is the species' own leaf, which a biome may replace; F: is always that leaf; wood is placed as logs. */
    private static BlockState state(Canvas c, String block) {
        BlockState mod = ModTrees.state(block);
        if (mod != null) return mod;
        if (block.startsWith("L:")) {
            Leaf own = Leaf.valueOf(block.substring(2).toUpperCase(java.util.Locale.ROOT));
            Leaf leaf = c.dye != null ? c.dye : own;
            return leaf.state();
        }
        if (block.startsWith("F:")) {
            // the digit after a dyed family named its hue
            return Leaf.valueOf(block.substring(2).replaceAll("\\d", "").toUpperCase(java.util.Locale.ROOT)).state();
        }
        if (block.indexOf('[') >= 0) return BarkBlocks.state(block);
        return switch (block) {
            case "snow" -> Blocks.SNOW.defaultBlockState();
            case "oak_wood" -> Blocks.OAK_LOG.defaultBlockState();
            case "birch_wood" -> Blocks.BIRCH_LOG.defaultBlockState();
            case "spruce_wood" -> Blocks.SPRUCE_LOG.defaultBlockState();
            case "jungle_wood" -> Blocks.JUNGLE_LOG.defaultBlockState();
            case "acacia_wood" -> Blocks.ACACIA_LOG.defaultBlockState();
            case "cherry_wood" -> Blocks.CHERRY_LOG.defaultBlockState();
            case "mangrove_wood" -> Blocks.MANGROVE_LOG.defaultBlockState();
            case "stripped_birch_wood" -> Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
            case "stripped_oak_wood" -> Blocks.STRIPPED_OAK_LOG.defaultBlockState();
            case "mushroom_stem" -> Blocks.MUSHROOM_STEM.defaultBlockState();
            case "red_mushroom_block" -> Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
            case "brown_mushroom_block" -> Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
            case "cave_vines", "cave_vines*", "cave_vines_plant", "cave_vines_plant*" -> Blocks.CAVE_VINES.defaultBlockState();
            default -> throw new IllegalStateException("Unknown tree block " + block);
        };
    }
}
