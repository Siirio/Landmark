package com.siirio.landmark;

/** Value noise ported from the preview, so seeded shapes look the same in game. */
public final class Noise {
    private Noise() {
    }

    public static long mix(long seed, long a, long b, long salt) {
        long h = seed + a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    public static double hash(long seed, int x, int z) {
        return (mix(seed, x, z, 0) >>> 11) * 0x1.0p-53;
    }

    public static double noise(long seed, double x, double z) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        double u = smooth(x - xi), v = smooth(z - zi);
        double a = hash(seed, xi, zi), b = hash(seed, xi + 1, zi), c = hash(seed, xi, zi + 1), d = hash(seed, xi + 1, zi + 1);
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
    }

    /** Fractal noise that damps detail on steep slopes: gullies and ridges like eroded rock. */
    public static double eroded(long seed, double x, double z, int octaves) {
        double sum = 0, amp = .5, dx = 0, dz = 0;
        for (int i = 0; i < octaves; i++) {
            int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
            double fx = x - xi, fz = z - zi, u = smooth(fx), v = smooth(fz);
            double a = hash(seed, xi, zi), b = hash(seed, xi + 1, zi), c = hash(seed, xi, zi + 1), d = hash(seed, xi + 1, zi + 1);
            double k = a - b - c + d;
            dx += 6 * fx * (1 - fx) * (b - a + k * v);
            dz += 6 * fz * (1 - fz) * (c - a + k * u);
            sum += amp * (a + (b - a) * u + (c - a) * v + k * u * v) / (1 + dx * dx + dz * dz);
            amp *= .5;
            double t = x * 1.6 - z * 1.2;
            z = x * 1.2 + z * 1.6;
            x = t;
        }
        return sum;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    public static double step(double a, double b, double x) {
        return smooth(Math.max(0, Math.min(1, (x - a) / (b - a))));
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
