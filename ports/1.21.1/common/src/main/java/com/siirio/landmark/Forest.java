package com.siirio.landmark;

import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/**
 * Which trees grow in a biome: species with weights, trunk spacing and the leaf family that
 * recolours them (or null). {@code great} names the one huge tree standing alone every so often, or "isles" for
 * the bonsai islets, or is null. Vanilla biomes are listed here, ours in bake/biomes.mjs.
 */
record Forest(Object[] species, int gap, Leaf dye, String great) {
    private static Forest of(int gap, Object... speciesAndWeights) {
        return new Forest(speciesAndWeights, gap, null, null);
    }

    /** Whether the broad oaks grow here; their crowns take far more room than other trees'. */
    boolean oaks() {
        for (Object s : species) {
            if (s == Trees.GRAND_OAK || s == Trees.SPLIT_OAK || s == Trees.TWISTED_OAK) return true;
        }
        return false;
    }

    static final Forest OAK = of(11, Trees.OAK, 6.0);
    static final Forest AUTUMN = of(11, Trees.MAPLE, 7.0, Trees.TALL_BIRCH, 2.0, Trees.OAK, 1.0);
    private static final Forest BIRCH = of(8, Trees.TALL_BIRCH, 6.0, Trees.YOUNG_BIRCH, 2.0);
    private static final Forest REDWOOD = of(22, Trees.REDWOOD, 6.0, Trees.TALL_SPRUCE, 2.0);
    private static final Forest TAIGA = of(11, Trees.TALL_SPRUCE, 6.0);
    private static final Forest SNOWY = of(9, Trees.SNOWY_SPRUCE, 8.0, Trees.WIND_PINE, .5);
    private static final Forest RAIN = of(11, Trees.KAPOK, 2.0, Trees.VINE_TREE, 4.0, Trees.PALM, 2.0);
    private static final Forest THIN_RAIN = of(24, Trees.VINE_TREE, 3.0, Trees.PALM, 3.0);
    private static final Forest DARK = of(13, Trees.TWISTED_OAK, 6.0, Trees.MUSHROOM, 1.2);
    private static final Forest SAVANNA = of(27, Trees.ACACIA, 5.0, Trees.BAOBAB, 1.0);
    private static final Forest MANGROVES = of(12, Trees.MANGROVE, 8.0, Trees.VINE_TREE, 1.0);
    private static final Forest CHERRIES = of(17, Trees.CHERRY, 5.0, Trees.WEEPING_CHERRY, 2.0);
    private static final Forest WILLOWS = of(21, Trees.WILLOW, 6.0);
    private static final Forest WINDSWEPT = of(15, Trees.WIND_PINE, 7.0);
    private static final Forest MUSHROOMS = of(13, Trees.MUSHROOM, 7.0, Trees.TWISTED_OAK, 1.0);
    private static final Forest MEADOW = of(42, Trees.OAK, 1.0, Trees.YOUNG_BIRCH, 1.0);
    private static final Forest PLAINS = of(56, Trees.OAK, 2.0, Trees.YOUNG_BIRCH, 1.0);
    private static final Forest TUNDRA = of(48, Trees.SNOWY_SPRUCE, 3.0);

    static final Map<ResourceKey<Biome>, Forest> BY_BIOME = Map.ofEntries(
            Map.entry(Biomes.FOREST, OAK), Map.entry(Biomes.FLOWER_FOREST, MEADOW), Map.entry(Biomes.MEADOW, MEADOW),
            Map.entry(Biomes.BIRCH_FOREST, BIRCH), Map.entry(Biomes.OLD_GROWTH_BIRCH_FOREST, BIRCH),
            Map.entry(Biomes.OLD_GROWTH_PINE_TAIGA, REDWOOD), Map.entry(Biomes.OLD_GROWTH_SPRUCE_TAIGA, TAIGA),
            Map.entry(Biomes.TAIGA, TAIGA), Map.entry(Biomes.SNOWY_TAIGA, SNOWY), Map.entry(Biomes.GROVE, SNOWY),
            Map.entry(Biomes.JUNGLE, RAIN), Map.entry(Biomes.BAMBOO_JUNGLE, THIN_RAIN), Map.entry(Biomes.SPARSE_JUNGLE, THIN_RAIN),
            Map.entry(Biomes.DARK_FOREST, DARK), Map.entry(Biomes.SAVANNA, SAVANNA), Map.entry(Biomes.SAVANNA_PLATEAU, SAVANNA),
            Map.entry(Biomes.WINDSWEPT_SAVANNA, SAVANNA), Map.entry(Biomes.MANGROVE_SWAMP, MANGROVES),
            Map.entry(Biomes.CHERRY_GROVE, CHERRIES), Map.entry(Biomes.SWAMP, WILLOWS),
            Map.entry(Biomes.WINDSWEPT_FOREST, WINDSWEPT), Map.entry(Biomes.WINDSWEPT_HILLS, WINDSWEPT),
            Map.entry(Biomes.MUSHROOM_FIELDS, MUSHROOMS), Map.entry(Biomes.PLAINS, PLAINS),
            Map.entry(Biomes.SUNFLOWER_PLAINS, PLAINS), Map.entry(Biomes.SNOWY_PLAINS, TUNDRA));
}
