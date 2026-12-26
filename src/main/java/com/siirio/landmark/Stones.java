package com.siirio.landmark;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.zip.InflaterInputStream;

/**
 * The standing stones: a wide, bare, level field of white monoliths, some pierced clean through. The ground stays
 * within a block of one level and nothing grows on it. The stones are the shapes of the former landmark.
 */
final class Stones {
    private static final int LEVEL = 66;
    /** At most one stone in each square of this side. */
    private static final int CELL = 22;
    /** How far a shape's blocks lie from its middle at most. */
    private static final int REACH = 12, SPAN = 2 * REACH + 1;
    private static final int[][][][] SHAPES = shapes();

    private Stones() {
    }

    /** True where the field may lie at all; far cheaper than {@link #share}. */
    static boolean region(long seed, int x, int z) {
        return Noise.noise(seed + 93, x / 620.0, z / 620.0) > .65;
    }

    /** How fully the field stands here, 0..1; {@code base} is the land's height before it. */
    static double share(long seed, int x, int z, Terrain.Climate climate, double base) {
        double region = Noise.noise(seed + 93, x / 620.0, z / 620.0);
        double t = climate.temperature();
        if (!Settings.biome("standing_stones") || region <= .65 || base < Terrain.SEA - 1 || t < -.35 || t > .55) return 0;
        return Noise.step(.65, .69, region) * Noise.step(.02, .08, climate.continents())
                * Noise.step(.06, .12, Land.river(climate)) * (1 - Noise.step(82, 104, base));
    }

    /** The field's own level at x,z: one block up or down from its baseline, in broad patches. */
    static int level(long seed, int x, int z) {
        double swell = Noise.noise(seed + 94, x / 34.0, z / 34.0);
        return swell > .62 ? LEVEL + 1 : swell < .38 ? LEVEL - 1 : LEVEL;
    }

    /** Raises the stones standing over this column: one of the twelve shapes to a cell, turned one of four ways. */
    static void raise(long seed, Terrain.Column column, int x, int z, Terrain.Climates climates) {
        if (!region(seed, x, z)) return;
        int minY = Terrain.Dim.OVERWORLD.minY;
        for (int i = Math.floorDiv(x, CELL) - 1; i <= Math.floorDiv(x, CELL) + 1; i++) {
            for (int k = Math.floorDiv(z, CELL) - 1; k <= Math.floorDiv(z, CELL) + 1; k++) {
                long h = Noise.mix(seed, i, k, 95);
                if (Math.floorMod(h >>> 40, 100L) >= 80) continue;
                int px = i * CELL + 3 + (int) Math.floorMod(h, CELL - 6L);
                int pz = k * CELL + 3 + (int) Math.floorMod(h >>> 8, CELL - 6L);
                if (Math.abs(x - px) > REACH || Math.abs(z - pz) > REACH) continue;
                Terrain.Climate there = climates.at(px, pz);
                if (share(seed, px, pz, there, Land.base(seed, px, pz, there)) < .999) continue;
                int shape = (int) Math.floorMod(h >>> 16, (long) SHAPES.length);
                int[] blocks = SHAPES[shape][(int) (h >>> 24 & 3)][(x - px + REACH) * SPAN + z - pz + REACH];
                if (blocks == null) continue;
                int foot = level(seed, px, pz);
                for (int block : blocks) {
                    int y = foot + (block >> 8);
                    if (y < column.ground - 4) continue;
                    column.blocks[y - minY] = (byte) block;
                    column.ground = Math.max(column.ground, y + 1);
                }
            }
        }
    }

    /** By shape, turn and column: each block as height above the foot times 256 plus its material. */
    private static int[][][][] shapes() {
        try (InputStream raw = Stones.class.getResourceAsStream("/data/landmark/stones.bin");
             DataInputStream in = new DataInputStream(new InflaterInputStream(raw))) {
            int[][][][] out = new int[in.readUnsignedByte()][4][SPAN * SPAN][];
            for (int[][][] shape : out) {
                for (int n = in.readUnsignedShort(); n > 0; n--) {
                    int x = in.readByte(), y = in.readByte(), z = in.readByte(), material = in.readUnsignedByte();
                    for (int turn = 0; turn < 4; turn++) {
                        int[] at = Groves.turn(turn, x, z);
                        int cell = (at[0] + REACH) * SPAN + at[1] + REACH;
                        int block = y << 8 | turned(material, turn);
                        int[] old = shape[turn][cell];
                        int[] grown = old == null ? new int[1] : Arrays.copyOf(old, old.length + 1);
                        grown[grown.length - 1] = block;
                        shape[turn][cell] = grown;
                    }
                }
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A stair (ids 100..115, four facings to a half) turns with its stone. */
    private static int turned(int material, int turn) {
        if (material < 100 || material >= 116) return material;
        int i = material - 100;
        return 100 + (i & ~3) + (i + turn & 3);
    }
}
