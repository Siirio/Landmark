package com.siirio.landmark;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import net.minecraft.world.level.biome.Biomes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

/**
 * Our climate biomes. The world is split into warped regions a few hundred blocks across; in each, a vanilla biome
 * becomes one of its variants that suit the region's climate, or stays vanilla. A pure function of seed and place.
 */
public final class Variants {
    private static final int REGION = 420;

    /** forest is null where nothing grows; box holds min and max of temperature, humidity and erosion. */
    record Variant(ResourceKey<Biome> key, double[] box, Forest forest) {
        private boolean allowed(Terrain.Climate c) {
            return Settings.biome(key.location().getPath()) && suits(c);
        }

        private boolean suits(Terrain.Climate c) {
            return c.temperature() >= box[0] && c.temperature() <= box[1] && c.humidity() >= box[2]
                    && c.humidity() <= box[3] && c.erosion() >= box[4] && c.erosion() <= box[5];
        }
    }

    private record Region(long seed, int x, int z) {
    }

    private static final Map<ResourceKey<Biome>, List<Variant>> BY_BASE = new HashMap<>();
    private static final Map<ResourceKey<Biome>, Variant> ALL = new LinkedHashMap<>();
    /** Climate at each region's centre: one value per 420x420 blocks explored. */
    private static final Map<Region, Terrain.Climate> CLIMATES = new ConcurrentHashMap<>();

    private static final ResourceKey<Biome> SHORE = key(Landmark.ID, "windswept_shore");
    private static final ResourceKey<Biome> RIVERWOOD = key(Landmark.ID, "waterside_taiga");
    private static final ResourceKey<Biome> TRAVERTINE = key(Landmark.ID, "travertine_coast");
    private static final ResourceKey<Biome> WARRENS = key(Landmark.ID, "exposed_rabbit_holes");
    private static final ResourceKey<Biome> STONES = key(Landmark.ID, "standing_stones");
    /** Where the dense waterside taiga may take over a river's banks. */
    private static final Set<ResourceKey<Biome>> BANKS = Set.of(Biomes.TAIGA, Biomes.FOREST, Biomes.PLAINS,
            Biomes.BIRCH_FOREST, Biomes.MEADOW, Biomes.SNOWY_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA,
            Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.WINDSWEPT_FOREST, Biomes.WINDSWEPT_HILLS);
    /** How far inland by continentalness the windswept shore reaches; vanilla's beach ends at -.11. */
    private static final double SHORE_INLAND = .08;
    private static final Set<ResourceKey<Biome>> KEEPS_ITS_PLACE = Set.of(Biomes.RIVER, Biomes.FROZEN_RIVER,
            Biomes.DRIPSTONE_CAVES, Biomes.LUSH_CAVES, Biomes.DEEP_DARK);

    static {
        try (InputStream in = Variants.class.getResourceAsStream("/data/landmark/variants.json")) {
            for (var element : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject o = element.getAsJsonObject();
                double[] box = new double[6];
                String[] axes = {"t", "h", "e"};
                for (int i = 0; i < 3; i++) {
                    JsonArray range = o.getAsJsonArray(axes[i]);
                    box[i * 2] = range == null ? -10 : range.get(0).getAsDouble();
                    box[i * 2 + 1] = range == null ? 10 : range.get(1).getAsDouble();
                }
                Variant variant = new Variant(key(Landmark.ID, o.get("id").getAsString()), box,
                        o.has("trees") ? forest(o.getAsJsonObject("trees")) : null);
                BY_BASE.computeIfAbsent(key("minecraft", o.get("base").getAsString()), k -> new ArrayList<>()).add(variant);
                ALL.put(variant.key(), variant);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private Variants() {
    }

    /** What grows in a biome, ours or vanilla; null where nothing does. */
    static Forest forestOf(ResourceKey<Biome> biome) {
        Variant ours = ALL.get(biome);
        return ours != null ? ours.forest() : Forest.BY_BIOME.get(biome);
    }

    private static ResourceKey<Biome> key(String namespace, String path) {
        return ResourceKey.create(Registries.BIOME, new ResourceLocation(namespace, path));
    }

    private static Forest forest(JsonObject trees) {
        List<Object> species = new ArrayList<>();
        for (var entry : trees.getAsJsonObject("species").entrySet()) {
            species.add(Trees.named(entry.getKey()));
            species.add(entry.getValue().getAsDouble());
        }
        Leaf dye = trees.has("dye") ? Leaf.valueOf(trees.get("dye").getAsString().toUpperCase(java.util.Locale.ROOT)) : null;
        String great = trees.has("great") ? trees.get("great").getAsString() : null;
        return new Forest(species.toArray(), trees.get("gap").getAsInt(), dye, great);
    }

    static Iterable<ResourceKey<Biome>> keys() {
        return ALL.keySet();
    }

    static void clear() {
        CLIMATES.clear();
    }

    /** The variant standing in for the vanilla biome {@code base} at x,z, or null to keep vanilla's. */
    static Variant pick(long seed, ResourceKey<Biome> base, int x, int z, Terrain.Climates climates) {
        // the stone field takes over whatever grew there, so it is asked first
        if (!KEEPS_ITS_PLACE.contains(base) && Stones.region(seed, x, z)) {
            Terrain.Climate here = climates.at(x, z);
            if (Stones.share(seed, x, z, here, Land.base(seed, x, z, here)) > .9) return ALL.get(STONES);
        }
        List<Variant> options = BY_BASE.get(base);
        if (options == null) return null;
        Variant shore = ALL.get(SHORE);
        // warped so that region borders wander instead of running straight
        double wx = x + (Noise.noise(seed ^ 0x5EED1L, x / 160.0, z / 160.0) - .5) * 190
                + (Noise.noise(seed ^ 0x5EED2L, x / 34.0, z / 34.0) - .5) * 30;
        double wz = z + (Noise.noise(seed ^ 0x5EED3L, x / 160.0, z / 160.0) - .5) * 190
                + (Noise.noise(seed ^ 0x5EED4L, x / 34.0, z / 34.0) - .5) * 30;
        int cellX = (int) Math.floor(wx / REGION), cellZ = (int) Math.floor(wz / REGION);
        double best = Double.MAX_VALUE, centreX = 0, centreZ = 0;
        long chosen = 0;
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int k = cellZ - 1; k <= cellZ + 1; k++) {
                long h = Noise.mix(seed, i, k, 31);
                double px = (i + .15 + .7 * (h & 0xFFFF) / 65536.0) * REGION;
                double pz = (k + .15 + .7 * (h >>> 16 & 0xFFFF) / 65536.0) * REGION;
                double d = (wx - px) * (wx - px) + (wz - pz) * (wz - pz);
                if (d < best) {
                    best = d;
                    centreX = px;
                    centreZ = pz;
                    chosen = h;
                }
            }
        }
        Region region = new Region(seed, (int) centreX, (int) centreZ);
        Terrain.Climate climate = CLIMATES.get(region);
        // not computeIfAbsent: climate sampling is too slow to hold the map's lock
        if (climate == null) CLIMATES.put(region, climate = climates.at(region.x(), region.z()));
        if (!KEEPS_ITS_PLACE.contains(base) && Terraces.region(seed, x, z)) {
            Terrain.Climate here = climates.at(x, z);
            double land = Land.base(seed, x, z, here);
            if (Terraces.travertine(seed, x, z, here, land)) return ALL.get(TRAVERTINE);
            if (Terraces.warren(seed, x, z, here, land) > .5) return ALL.get(WARRENS);
        }
        // a ribbon along the water: cool country, on stretches of river and lake rather than all of them
        if (BANKS.contains(base) && Settings.biome(RIVERWOOD.location().getPath())) {
            Terrain.Climate here = climates.at(x, z);
            if (here.temperature() > -.5 && here.temperature() < .2 && here.continents() > -.1
                    && Land.river(here) < .09 && Noise.noise(seed ^ 0x7A16AL, wx / 900.0, wz / 900.0) > .56) {
                return ALL.get(RIVERWOOD);
            }
        }
        // a shore region also takes the flat coast behind its beach: the beach alone is too thin for its trees
        if (!options.contains(shore) && !KEEPS_ITS_PLACE.contains(base)) {
            double continents = climates.at(x, z).continents();
            if (continents > -.16 && continents < SHORE_INLAND && drawn(BY_BASE.get(Biomes.BEACH), climate, chosen) == shore) {
                return shore;
            }
        }
        return drawn(options, climate, chosen);
    }

    /** The variant a region rolled out of {@code options}, or null to keep vanilla's. */
    private static Variant drawn(List<Variant> options, Terrain.Climate climate, long chosen) {
        int fitting = 0;
        for (Variant variant : options) if (variant.allowed(climate)) fitting++;
        if (fitting == 0) return null;
        // vanilla keeps most regions, however many of ours suit them
        double share = Math.min(.12, .35 / fitting);
        int roll = (int) ((chosen >>> 32 & 0xFFFF) / 65536.0 / share);
        for (Variant variant : options) {
            if (variant.allowed(climate) && roll-- == 0) return variant;
        }
        return null;
    }
}
