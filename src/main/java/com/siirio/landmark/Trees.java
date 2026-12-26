package com.siirio.landmark;

/** The tree species by name. Their shapes are the preview's own, see Templates. */
final class Trees {
    private Trees() {
    }

    @FunctionalInterface
    interface Species {
        void grow(Canvas c, int x, int y, int z);
    }

    static final Species OAK = Templates.species("oak");
    static final Species GRAND_OAK = Templates.species("grand_oak");
    static final Species SPLIT_OAK = Templates.species("split_oak");
    static final Species TWISTED_OAK = Templates.species("twisted_oak");
    static final Species AUTUMN_BIRCH = Templates.species("autumn_birch");
    static final Species MAPLE = Templates.species("maple");
    static final Species CHERRY = Templates.species("cherry");
    static final Species WEEPING_CHERRY = Templates.species("weeping_cherry");
    static final Species WILLOW = Templates.species("willow");
    static final Species MANGROVE = Templates.species("mangrove");
    static final Species VINE_TREE = Templates.species("vine_tree");
    static final Species KAPOK = Templates.species("kapok");
    static final Species PALM = Templates.species("palm");
    static final Species ACACIA = Templates.species("acacia");
    static final Species BAOBAB = Templates.species("baobab");
    static final Species CRAG_TREE = Templates.species("crag_tree");
    static final Species GOLDEN_TREE = Templates.species("golden_tree");
    static final Species TALL_SPRUCE = Templates.species("tall_spruce");
    static final Species SNOWY_SPRUCE = Templates.species("snowy_spruce");
    static final Species CYPRESS = Templates.species("cypress");
    static final Species REDWOOD = Templates.species("redwood");
    static final Species WIND_PINE = Templates.species("wind_pine");
    static final Species STONE_PINE = Templates.species("stone_pine");
    static final Species MUSHROOM = Templates.species("mushroom");
    static final Species TALL_BIRCH = Templates.species("tall_birch");
    static final Species YOUNG_BIRCH = Templates.species("young_birch");
    static final Species ASPEN = Templates.species("aspen");
    static final Species UMBRELLA_SPRUCE = Templates.species("umbrella_spruce");

    /** By the name bake/biomes.mjs uses in a biome's tree mix. */
    static Species named(String name) {
        return switch (name) {
            case "oak" -> OAK;
            case "grand_oak" -> GRAND_OAK;
            case "split_oak" -> SPLIT_OAK;
            case "twisted_oak" -> TWISTED_OAK;
            case "autumn_birch" -> AUTUMN_BIRCH;
            case "maple" -> MAPLE;
            case "cherry" -> CHERRY;
            case "weeping_cherry" -> WEEPING_CHERRY;
            case "willow" -> WILLOW;
            case "mangrove" -> MANGROVE;
            case "vine_tree" -> VINE_TREE;
            case "kapok" -> KAPOK;
            case "palm" -> PALM;
            case "acacia" -> ACACIA;
            case "baobab" -> BAOBAB;
            case "crag_tree" -> CRAG_TREE;
            case "golden_tree" -> GOLDEN_TREE;
            case "tall_spruce" -> TALL_SPRUCE;
            case "snowy_spruce" -> SNOWY_SPRUCE;
            case "cypress" -> CYPRESS;
            case "redwood" -> REDWOOD;
            case "wind_pine" -> WIND_PINE;
            case "stone_pine" -> STONE_PINE;
            case "mushroom" -> MUSHROOM;
            case "tall_birch" -> TALL_BIRCH;
            case "young_birch" -> YOUNG_BIRCH;
            case "aspen" -> ASPEN;
            case "umbrella_spruce" -> UMBRELLA_SPRUCE;
            case "crag" -> Crags.CRAG;
            case "sway" -> Groves.SWAY;
            case "shore_rock" -> Groves.SHORE_ROCK;
            case "frost_small" -> Groves.FROST_SMALL;
            case "frost_great" -> Groves.FROST_GREAT;
            case "jacaranda" -> Groves.JACARANDA;
            default -> throw new IllegalArgumentException("Unknown tree " + name);
        };
    }
}
