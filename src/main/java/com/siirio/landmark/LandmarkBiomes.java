package com.siirio.landmark;

import java.util.List;
import java.util.Comparator;
import java.util.ArrayList;
import com.mojang.datafixers.util.Pair;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Replaces vanilla biomes with ours while a chunk's biomes are filled: each landform gets its preview biome from
 * just under its surface upwards (deeper stays natural), elsewhere a climate variant may stand in at any depth.
 */
public final class LandmarkBiomes {
    /** Spacing of the /locate search; regions are hundreds of blocks across. */
    private static final int STEP = 64;
    /** Quart heights asked: far above the land, where depth never selects a cave biome, then three underground. */
    private static final int[] SAMPLES = {78, 8, 0, -8};

    private LandmarkBiomes() {
    }

    private static Holder<Biome> holder(Registry<Biome> biomes, String name) {
        return biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME, new ResourceLocation(Landmark.ID, name)));
    }

    /**
     * The biomes of an Overworld source plus ours. Null where they do not belong, or before the server can
     * name them.
     */
    public static Set<Holder<Biome>> withVariants(BiomeSource source, Set<Holder<Biome>> natural) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !(source instanceof MultiNoiseBiomeSource)
                || natural.stream().noneMatch(biome -> biome.is(Biomes.PLAINS))) return null;
        Registry<Biome> biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        Set<Holder<Biome>> all = new LinkedHashSet<>(natural);
        for (ResourceKey<Biome> key : Variants.keys()) all.add(biomes.getHolderOrThrow(key));
        // decoration skips any biome not listed here, and a landmark's trees with it
        for (String name : Scene.INDEX.biomes().values()) all.add(holder(biomes, name));
        return all;
    }

    /** What the variant choice makes of a natural biome at x,z. */
    private static Holder<Biome> effective(Registry<Biome> biomes, Holder<Biome> natural, int x, int z,
                                           TerrainFunction function) {
        var key = natural.unwrapKey().orElse(null);
        Variants.Variant variant = key == null ? null : Variants.pick(function.terrain().seed, key, x, z, function);
        return variant == null ? natural : biomes.getHolderOrThrow(variant.key());
    }

    /**
     * The nearest of our biomes that matches, for /locate biome. Vanilla only searches its biome source, which
     * knows nothing of them, and may answer with a place where ours has replaced the biome it found.
     */
    public static Pair<BlockPos, Holder<Biome>> nearest(ServerLevel level, Predicate<Holder<Biome>> wanted,
                                                        BlockPos from, int radius,
                                                        Pair<BlockPos, Holder<Biome>> natural) {
        RandomState random = level.getChunkSource().randomState();
        TerrainFunction function = TerrainFunction.of(random.router());
        if (function == null || function.dim != Terrain.Dim.OVERWORLD) return natural;
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        long seed = function.terrain().seed;

        Pair<BlockPos, Holder<Biome>> found = null;
        boolean replaced = false;
        if (natural != null) {
            BlockPos at = natural.getFirst();
            Holder<Biome> here = effective(biomes, natural.getSecond(), at.getX(), at.getZ(), function);
            if (here == natural.getSecond()) found = natural;
            else if (wanted.test(here)) found = Pair.of(at, here);
            else replaced = true;
        }
        double distance = found == null ? Double.MAX_VALUE : across(found.getFirst(), from);

        Map<String, Holder<Biome>> matching = new HashMap<>();
        for (String name : Scene.INDEX.biomes().values()) {
            Holder<Biome> biome = holder(biomes, name);
            if (wanted.test(biome)) matching.put(name, biome);
        }
        if (!matching.isEmpty()) {
            int cell = Landforms.CELL;
            // landforms are far apart, and asking a cell is cheap: look three times as far as vanilla
            int reach = radius * 3;
            for (int dx = -reach; dx <= reach; dx += cell) {
                for (int dz = -reach; dz <= reach; dz += cell) {
                    Terrain.Site site = Landforms.at(seed, from.getX() + dx, from.getZ() + dz, function);
                    if (site == null) continue;
                    Holder<Biome> biome = matching.get(Scene.INDEX.biomes().get(site.id()));
                    if (biome == null) continue;
                    BlockPos centre = new BlockPos(site.centreX(), 0, site.centreZ());
                    double d = across(centre, from);
                    if (d < distance) {
                        distance = d;
                        found = Pair.of(centre.atY(Columns.ground(random, site.centreX(), site.centreZ()) + 2), biome);
                    }
                }
            }
        }

        Holder<Biome> ice = holder(biomes, IceRoads.BIOME);
        if (wanted.test(ice)) {
            int[] at = IceRoads.nearest(seed, null, from.getX(), from.getZ(), function);
            if (at != null) {
                BlockPos centre = new BlockPos(at[0], 0, at[1]);
                double d = across(centre, from);
                if (d < distance) {
                    distance = d;
                    found = Pair.of(centre.atY(Columns.ground(random, at[0], at[1]) + 2), ice);
                }
            }
        }

        boolean variants = false;
        for (ResourceKey<Biome> key : Variants.keys()) variants |= wanted.test(biomes.getHolderOrThrow(key));
        if (!variants && !replaced) return found;

        var source = level.getChunkSource().getGenerator().getBiomeSource();
        // square rings outwards; the first hit can still be beaten by a nearer one on a later ring's edge
        for (int ring = 0; ring * STEP <= radius && ring * STEP < distance; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int side = 0; side < 4; side++) {
                    int x = from.getX() + STEP * (side < 2 ? i : side == 2 ? -ring : ring);
                    int z = from.getZ() + STEP * (side == 0 ? -ring : side == 1 ? ring : i);
                    double d = across(new BlockPos(x, 0, z), from);
                    if (d >= distance) continue;
                    for (int quartY : SAMPLES) {
                        Holder<Biome> biome = effective(biomes,
                                source.getNoiseBiome(x >> 2, quartY, z >> 2, random.sampler()), x, z, function);
                        // a landform only takes over the surface, so caves under one still count
                        boolean surface = quartY == SAMPLES[0];
                        if (!wanted.test(biome) || surface && Landforms.biome(seed, x, z, function) != null) continue;
                        distance = d;
                        int y = surface ? Columns.ground(random, x, z) + 2 : quartY * 4;
                        found = Pair.of(new BlockPos(x, y, z), biome);
                        break;
                    }
                }
            }
        }
        return found;
    }

    /** The name a player types for a landmark: its id without the preview's numbers, so both seeds of one match. */
    static String landmarkName(String id) {
        return id.replaceFirst("^(\\d+_|saved_)", "").replaceFirst("_\\d+$", "");
    }

    /** The names /locate landmark knows in this dimension. */
    static java.util.stream.Stream<String> landmarkNames(ServerLevel level) {
        TerrainFunction function = TerrainFunction.of(level.getChunkSource().randomState().router());
        if (function == null) return java.util.stream.Stream.empty();
        java.util.List<String> ids = switch (function.dim) {
            case OVERWORLD -> java.util.stream.Stream.of(Scene.INDEX.overworld(), Scene.INDEX.cave(), IceRoads.TRACKS)
                    .flatMap(java.util.List::stream).toList();
            case NETHER -> Scene.INDEX.nether();
            case END -> Scene.INDEX.end();
        };
        return ids.stream().map(LandmarkBiomes::landmarkName).distinct();
    }

    /** A place to stand at the nearest Nether, End or cave landmark of that name. */
    private static BlockPos inside(TerrainFunction function, RandomState random, Terrain.Site site) {
        if (site == null) return null;
        int x = site.centreX(), z = site.centreZ();
        Terrain.Column column = Columns.column(random, x, z);
        int minY = function.dim.minY;
        // the first opening above the lava sea, or above the deep for a cave; else on top of what stands there
        int from = function.dim == Terrain.Dim.NETHER ? 33 : function.dim == Terrain.Dim.OVERWORLD ? -50 : 1;
        for (int y = from; y < minY + function.dim.height - 1; y++) {
            if (column.blocks[y - minY] == Terrain.AIR && column.blocks[y - minY - 1] != Terrain.AIR
                    && !Terrain.liquid(column.blocks[y - minY - 1])) {
                return new BlockPos(x, y, z);
            }
        }
        return new BlockPos(x, 100, z);
    }

    /** The centre of the nearest landmark of that name, or null within 64 000 blocks. */
    static BlockPos nearestLandmark(ServerLevel level, String name, BlockPos from) {
        RandomState random = level.getChunkSource().randomState();
        TerrainFunction function = TerrainFunction.of(random.router());
        if (function == null) return null;
        long seed = function.terrain().seed;
        if (function.dim != Terrain.Dim.OVERWORLD) {
            return inside(function, random, Realms.nearest(seed, function.dim, name, from.getX(), from.getZ()));
        }
        if (Scene.INDEX.cave().stream().anyMatch(id -> landmarkName(id).equals(name))) {
            return inside(function, random, CaveScenes.nearest(seed, name, from.getX(), from.getZ(), function));
        }
        if (IceRoads.TRACKS.contains(name)) {
            int[] at = IceRoads.nearest(seed, name, from.getX(), from.getZ(), function);
            return at == null ? null : new BlockPos(at[0], Columns.ground(random, at[0], at[1]) + 2, at[1]);
        }
        int cell = Landforms.CELL;
        List<String> scenes = Scene.INDEX.overworld().stream().filter(id -> landmarkName(id).equals(name)).toList();
        if (scenes.isEmpty()) return null;
        BlockPos found = null;
        double distance = Double.MAX_VALUE;
        // square rings of cells outwards; a later ring can still hold a nearer one than a corner hit
        for (int ring = 0; ring <= 100 && (ring - 1) * cell < distance && level.getServer().isRunning(); ring++) {
            List<int[]> cells = new ArrayList<>();
            for (int i = -ring; i <= ring; i++) {
                for (int k = -ring; k <= ring; k += Math.abs(i) == ring ? 1 : Math.max(1, 2 * ring)) {
                    cells.add(new int[]{from.getX() + i * cell, from.getZ() + k * cell});
                }
            }
            // a cell's site is slow to work out and independent of the others, so a ring is asked all at once
            BlockPos nearest = cells.parallelStream()
                    .filter(at -> Landforms.mayHold(seed, at[0], at[1], scenes, function))
                    .map(at -> Landforms.at(seed, at[0], at[1], function))
                    .filter(site -> site != null && landmarkName(site.id()).equals(name))
                    .map(site -> new BlockPos(site.centreX(), 0, site.centreZ()))
                    .min(Comparator.comparingDouble(centre -> across(centre, from)))
                    .orElse(null);
            if (nearest != null && across(nearest, from) < distance) {
                distance = across(nearest, from);
                found = nearest;
            }
        }
        return found == null ? null : found.atY(Columns.ground(random, found.getX(), found.getZ()) + 2);
    }

    private static double across(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** The resolver for one chunk: every column is asked once per height, so its answers are kept. */
    public static BiomeResolver wrap(BiomeResolver natural, RandomState random) {
        TerrainFunction function = TerrainFunction.of(random.router());
        var server = ServerLifecycleHooks.getCurrentServer();
        if (function == null || function.dim != Terrain.Dim.OVERWORLD || server == null) return natural;
        Registry<Biome> biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        long seed = function.terrain().seed;
        int[] atX = new int[16], atZ = new int[16], floor = new int[16];
        boolean[] known = new boolean[16];
        @SuppressWarnings("unchecked")
        Holder<Biome>[] landform = new Holder[16], from = new Holder[16], to = new Holder[16];
        return (x, y, z, sampler) -> {
            int slot = x & 3 | (z & 3) << 2;
            int blockX = x * 4 + 2, blockZ = z * 4 + 2;
            if (!known[slot] || atX[slot] != x || atZ[slot] != z) {
                known[slot] = true;
                atX[slot] = x;
                atZ[slot] = z;
                from[slot] = null;
                String name = Landforms.biome(seed, blockX, blockZ, function);
                landform[slot] = name == null ? null : holder(biomes, name);
                if (name != null) floor[slot] = Columns.floor(random, blockX, blockZ) - 12;
            }
            if (landform[slot] != null && y * 4 >= floor[slot]) return landform[slot];
            Holder<Biome> vanilla = natural.getNoiseBiome(x, y, z, sampler);
            if (vanilla != from[slot]) {
                from[slot] = vanilla;
                to[slot] = effective(biomes, vanilla, blockX, blockZ, function);
            }
            return to[slot];
        };
    }
}
