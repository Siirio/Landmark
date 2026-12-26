package com.siirio.landmark;

import com.mojang.serialization.Codec;
import com.siirio.landmark.mixin.ContextAccessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Paints landform rock, water and lava. Returns nothing for plain soil and rock, so biomes dress them. */
public final class TerrainSurface implements SurfaceRules.RuleSource {
    public static final ResourceKey<NormalNoise.NoiseParameters> SEED =
            ResourceKey.create(Registries.NOISE, ResourceLocation.fromNamespaceAndPath(Landmark.ID, "seed"));
    public static final KeyDispatchDataCodec<TerrainSurface> CODEC = KeyDispatchDataCodec.of(
            Codec.STRING.fieldOf("dimension").xmap(d -> new TerrainSurface(Terrain.Dim.valueOf(d)), r -> r.dim.name()).codec()
                    .fieldOf("rule"));

    private final Terrain.Dim dim;

    private TerrainSurface(Terrain.Dim dim) {
        this.dim = dim;
    }

    /** {@code rules} with ours in front; unchanged in worlds that are not ours. */
    public static SurfaceRules.RuleSource before(net.minecraft.world.level.levelgen.RandomState random,
                                                 SurfaceRules.RuleSource rules) {
        TerrainFunction function = TerrainFunction.of(random.router());
        return function == null ? rules : SurfaceRules.sequence(new TerrainSurface(function.dim), rules);
    }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        Terrain terrain = Terrain.of(TerrainFunction.seedOf(
                ((ContextAccessor) (Object) context).landmark$randomState().getOrCreateNoise(SEED)));
        return (x, y, z) -> {
            // the bedrock layers stay as the rules behind us lay them
            if (dim != Terrain.Dim.END && (y < dim.minY + 5 || dim == Terrain.Dim.NETHER && y >= dim.height - 5)) return null;
            // the noise step on this thread usually left the column; other threads ask the density function
            Terrain.Column column = terrain.peek(dim, x, z);
            if (column == null) {
                TerrainFunction.of(((ContextAccessor) (Object) context).landmark$randomState().router())
                        .compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, y, z));
                column = terrain.peek(dim, x, z);
                if (column == null) return null;
            }
            int i = y - dim.minY;
            // Nether lava is poured by the aquifer; painting it here would set it into vanilla rock at a rim
            BlockState state = i < 0 || i >= column.blocks.length
                    || dim == Terrain.Dim.NETHER && column.blocks[i] == 41 ? null : Materials.get(column.blocks[i]);
            return state;
        };
    }

    @Override
    public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() {
        return CODEC;
    }
}
