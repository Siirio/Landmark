package com.siirio.landmark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * The terrain as a density function, so the vanilla noise generator, DH and DH Turbo all read it.
 * Modes: final density, preliminary ground (caves ignored) and biome depth.
 */
public final class TerrainFunction implements DensityFunction, Terrain.Climates {
    public static final String FINAL = "final", GROUND = "ground", DEPTH = "depth";

    private static final MapCodec<TerrainFunction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(f -> f.dim.name()),
            Codec.STRING.fieldOf("mode").forGetter(f -> f.mode),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(f -> f.continents),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("erosion").forGetter(f -> f.erosion),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(f -> f.ridges),
            NoiseHolder.CODEC.fieldOf("seed").forGetter(f -> f.seedNoise),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("offset", DensityFunctions.zero()).forGetter(f -> f.offset),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("factor", DensityFunctions.zero()).forGetter(f -> f.factor),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("jaggedness", DensityFunctions.zero()).forGetter(f -> f.jaggedness),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("temperature", DensityFunctions.zero()).forGetter(f -> f.temperature),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("vegetation", DensityFunctions.zero()).forGetter(f -> f.vegetation)
    ).apply(i, (dim, mode, c, e, r, seed, o, f, j, t, v) ->
            new TerrainFunction(Terrain.Dim.valueOf(dim), mode, c, e, r, seed, o, f, j, t, v)));
    public static final KeyDispatchDataCodec<TerrainFunction> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    public final Terrain.Dim dim;
    private final String mode;
    private final DensityFunction continents, erosion, ridges;
    /** Vanilla's own terrain shape: height, flatness and peak sharpness for the climate at a column. */
    private final DensityFunction offset, factor, jaggedness;
    private final DensityFunction temperature, vegetation;
    private final NoiseHolder seedNoise;
    private Terrain terrain;

    private TerrainFunction(Terrain.Dim dim, String mode, DensityFunction continents, DensityFunction erosion,
                            DensityFunction ridges, NoiseHolder seedNoise, DensityFunction offset,
                            DensityFunction factor, DensityFunction jaggedness, DensityFunction temperature,
                            DensityFunction vegetation) {
        this.temperature = temperature;
        this.vegetation = vegetation;
        this.dim = dim;
        this.mode = mode;
        this.continents = continents;
        this.erosion = erosion;
        this.ridges = ridges;
        this.seedNoise = seedNoise;
        this.offset = offset;
        this.factor = factor;
        this.jaggedness = jaggedness;
    }

    /** The world seed is not handed to density functions; a seeded noise sample stands in for it. */
    public static long seedOf(NormalNoise noise) {
        long seed = 0;
        for (int i = 1; i <= 3; i++) {
            seed = Noise.mix(seed, Double.doubleToLongBits(noise.getValue(i * 17.31, i * 5.77, i * 41.9)), i, 7);
        }
        return seed;
    }

    /** The router keeps the function behind registry holders; this finds it. Null in other worlds. */
    public static TerrainFunction find(DensityFunction function) {
        while (function instanceof net.minecraft.world.level.levelgen.DensityFunctions.HolderHolder holder) {
            function = holder.function().value();
        }
        return function instanceof TerrainFunction terrain ? terrain : null;
    }

    /**
     * Vanilla caches climate per 4x4 blocks. Height follows it closely here, so it is read at the four
     * surrounding corners and blended; otherwise steep banks come out as 4-block slabs.
     */
    Terrain.Climate climate(int x, int z) {
        int x0 = x & ~3, z0 = z & ~3;
        double u = (x - x0) / 4.0, v = (z - z0) / 4.0;
        var a = new SinglePointContext(x0, 0, z0);
        var b = new SinglePointContext(x0 + 4, 0, z0);
        var c = new SinglePointContext(x0, 0, z0 + 4);
        var d = new SinglePointContext(x0 + 4, 0, z0 + 4);
        return new Terrain.Climate(blend(continents, a, b, c, d, u, v), blend(erosion, a, b, c, d, u, v),
                blend(ridges, a, b, c, d, u, v), blend(offset, a, b, c, d, u, v), blend(factor, a, b, c, d, u, v),
                blend(jaggedness, a, b, c, d, u, v), blend(temperature, a, b, c, d, u, v),
                blend(vegetation, a, b, c, d, u, v));
    }

    private static double blend(DensityFunction f, FunctionContext a, FunctionContext b, FunctionContext c,
                                FunctionContext d, double u, double v) {
        return Noise.lerp(Noise.lerp(f.compute(a), f.compute(b), u), Noise.lerp(f.compute(c), f.compute(d), u), v);
    }

    @Override
    public Terrain.Climate at(int x, int z) {
        return dim == Terrain.Dim.OVERWORLD ? climate(x, z) : Terrain.Climate.NONE;
    }

    /** The terrain of a world's router, or null. Caves wrap the final density, so depth is asked too. */
    public static TerrainFunction of(net.minecraft.world.level.levelgen.NoiseRouter router) {
        TerrainFunction function = find(router.finalDensity());
        if (function == null) function = find(router.depth());
        // Nether and End mix their density with vanilla's, so theirs is kept in the unused aquifer barrier slot
        return function != null ? function : find(router.barrierNoise());
    }

    public Terrain terrain() {
        Terrain t = terrain;
        if (t == null) terrain = t = Terrain.of(seedOf(seedNoise.noise()));
        return t;
    }

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX(), y = context.blockY(), z = context.blockZ();
        Terrain.Column column = terrain().peek(dim, x, z);
        if (column == null) {
            column = terrain().column(dim, x, z, this);
        }
        // from the floor, not the top: the floor under an arch must not count as deep underground
        if (mode.equals(DEPTH)) return Math.max(-1.5, Math.min(1.5, (column.floor - y) / 128.0));
        if (mode.equals(GROUND)) return y < column.ground ? 1 : -1;
        if (mode.equals("weight")) return column.weight;
        int i = y - dim.minY;
        if (mode.equals("scene")) return column.weight > 0 && i >= 0 && i < column.solid.length ? column.solid[i] : 0;
        int material = i < 0 || i >= column.blocks.length ? Terrain.AIR : column.blocks[i];
        if (mode.equals("keep")) {
            if (material == 8 || material == 41 || material == Caves.BANK) return .25;
            // a landmark's own rock is never hollowed by noise caves
            return material != Terrain.AIR && column.owns(y) ? .25 : -1;
        }
        // small magnitudes leave room for the structure beardifier to flatten ground around buildings; above the
        // ground they grow with the height, so it can draw a slope up to a floor instead of a slab in the air
        if (material != Terrain.AIR) return .25;
        return y < column.ground ? -.25 : -Math.min(.25, .025 * (y - column.ground + 1));
    }

    @Override
    public void fillArray(double[] values, ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new TerrainFunction(dim, mode, continents.mapAll(visitor), erosion.mapAll(visitor),
                ridges.mapAll(visitor), visitor.visitNoise(seedNoise), offset.mapAll(visitor), factor.mapAll(visitor),
                jaggedness.mapAll(visitor),
                temperature.mapAll(visitor), vegetation.mapAll(visitor)));
    }

    @Override
    public double minValue() {
        return -1.5;
    }

    @Override
    public double maxValue() {
        return 1.5;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KEY_CODEC;
    }
}
