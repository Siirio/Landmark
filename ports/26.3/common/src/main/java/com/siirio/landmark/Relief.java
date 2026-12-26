package com.siirio.landmark;

/**
 * The middle level between mountains and plains: the lowland is split into regions about 900 blocks across,
 * each with its own ground, blended where they meet, and is strewn with small features a short walk apart.
 */
final class Relief {
    private static final int CELL = 900;
    /** Width of the band in which two regions cross-fade. */
    private static final double BLEND = 260;

    /** One small feature at most in each square of this side. */
    private static final int SPOT = 150;

    private Relief() {
    }

    /** Knolls, steep-sided buttes and hollows: something to walk to in any direction. */
    static double features(long seed, double x, double z) {
        int cellX = (int) Math.floor(x / SPOT), cellZ = (int) Math.floor(z / SPOT);
        double wobble = Noise.noise(seed + 61, x / 29, z / 29) - .5, sum = 0;
        for (int cx = cellX - 1; cx <= cellX + 1; cx++) {
            for (int cz = cellZ - 1; cz <= cellZ + 1; cz++) {
                long h = Noise.mix(seed, cx, cz, 60);
                if (Math.floorMod(h >>> 40, 100L) >= 70) continue;
                int kind = (int) Math.floorMod(h >>> 32, 4L);
                double px = (cx + (h & 255) / 255.0) * SPOT, pz = (cz + (h >>> 8 & 255) / 255.0) * SPOT;
                double size = (h >>> 16 & 255) / 255.0, rise = (h >>> 24 & 255) / 255.0;
                double radius = kind == 0 ? 22 + 20 * size : 38 + 50 * size;
                double t = Math.hypot(x - px, z - pz) / radius + wobble * .7;
                if (t >= 1) continue;
                sum += switch (kind) {
                    // a butte: flat top and steep sides, where the rock shows
                    case 0 -> (15 + 17 * rise) * Noise.step(1, .72, t);
                    case 1 -> -(7 + 10 * rise) * Noise.step(1, .25, t);
                    default -> (12 + 24 * rise) * Noise.step(1, 0, t);
                };
            }
        }
        // and everywhere between them the ground swells and dips
        return sum + (Noise.eroded(seed + 62, x / 60, z / 60, 3) - .47) * 34;
    }

    /** Blocks to add to the lowland at x,z. */
    static double at(long seed, double x, double z) {
        double wx = x + (Noise.noise(seed + 40, x / 330, z / 330) - .5) * 260;
        double wz = z + (Noise.noise(seed + 41, x / 330, z / 330) - .5) * 260;
        int cellX = (int) Math.floor(wx / CELL), cellZ = (int) Math.floor(wz / CELL);
        double[] distance = new double[9];
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < 9; i++) {
            int cx = cellX + i % 3 - 1, cz = cellZ + i / 3 - 1;
            long h = Noise.mix(seed, cx, cz, 42);
            double px = (cx + .25 + .5 * (h & 1023) / 1023.0) * CELL, pz = (cz + .25 + .5 * (h >>> 10 & 1023) / 1023.0) * CELL;
            distance[i] = Math.hypot(wx - px, wz - pz);
            nearest = Math.min(nearest, distance[i]);
        }
        double sum = 0, total = 0;
        for (int i = 0; i < 9; i++) {
            double w = 1 - (distance[i] - nearest) / BLEND;
            if (w <= 0) continue;
            w *= w;
            int cx = cellX + i % 3 - 1, cz = cellZ + i / 3 - 1;
            sum += w * height(seed, character(seed, cx, cz), x, z);
            total += w;
        }
        return sum / total;
    }

    /**
     * 0 is calm: the cell that draws the lowest number among its four neighbours, so about one in five and never
     * two side by side. The others share the rest.
     */
    private static int character(long seed, int cx, int cz) {
        long own = Noise.mix(seed, cx, cz, 43) >>> 1;
        if (own < Noise.mix(seed, cx + 1, cz, 43) >>> 1 && own < Noise.mix(seed, cx - 1, cz, 43) >>> 1
                && own < Noise.mix(seed, cx, cz + 1, 43) >>> 1 && own < Noise.mix(seed, cx, cz - 1, 43) >>> 1) return 0;
        return 1 + (int) Math.floorMod(Noise.mix(seed, cx, cz, 44), 4L);
    }

    private static double height(long seed, int character, double x, double z) {
        return switch (character) {
            // rolling hills
            case 1 -> (Noise.eroded(seed + 45, x / 190, z / 190, 3) - .45) * 62;
            // broad valleys: a floor, clear sides, level ground above
            case 2 -> Noise.step(.1, .42, Math.abs(2 * Noise.noise(seed + 46, x / 380, z / 380) - 1)) * 32 - 8
                    + (Noise.eroded(seed + 47, x / 90, z / 90, 3) - .47) * 8;
            // low escarpments and stepped plateaus
            case 3 -> {
                double n = Noise.noise(seed + 48, x / 420, z / 420) + (Noise.eroded(seed + 49, x / 100, z / 100, 3) - .47) * .12;
                yield 13 * (Noise.step(.34, .36, n) + Noise.step(.5, .52, n) + Noise.step(.66, .68, n)) - 10;
            }
            // rocky highland with small ridges
            case 4 -> {
                double crest = 1 - Math.abs(2 * Noise.noise(seed + 50, x / 140, z / 140) - 1);
                yield 8 + 30 * crest * crest + (Noise.eroded(seed + 51, x / 60, z / 60, 3) - .47) * 18;
            }
            // the calmest ground: low swells, never a table
            default -> (Noise.eroded(seed + 52, x / 150, z / 150, 3) - .47) * 26;
        };
    }
}
