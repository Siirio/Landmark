package com.siirio.landmark;

import java.util.HashMap;
import java.util.Map;

/** The climate each preview scene may stand in, judged from its own surface, water and biome. */
final class LandformRules {
    record Rule(double coldest, double hottest, double driest, double wettest) {
        boolean fits(Terrain.Climate c, double slack) {
            return c.temperature() >= coldest - slack && c.temperature() <= hottest + slack
                    && c.humidity() >= driest - slack && c.humidity() <= wettest + slack;
        }
    }

    private static final Map<String, Rule> RULES = new HashMap<>();

    static {
        // temperature from, to, humidity from, to; shores and water
        rule(-2, .2, -2, 2, "fjord");
        rule(-.45, .2, -2, 2, "saved_fjord");
        rule(-.45, .55, -2, 2, "sea_cliffs", "127_shattered_coast", "seven_sisters", "braided_delta");
        rule(-.15, .55, -.2, 2, "basalt_staircase", "golden_sentinel");
        rule(-.15, 2, -2, 2, "101_great_blue_hole");
        rule(.2, 2, -2, 2, "whale_bone_coast");
        rule(.0, 2, -2, 2, "102_honeycomb_pits");
        rule(-.15, .55, -2, 2, "114_lattice_cliffs");
        rule(-.15, 2, -2, 2, "island_chain", "110_table_islands", "stepped_sea", "broken_crown", "terrace_pools");
        // inland water
        rule(-.45, .55, -.1, 2, "117_spilling_lake", "118_horseshoe_falls", "125_double_gorge_falls");
        rule(-.45, .55, -.2, 2, "sky_roots", "mirror_pillars");
        // hot and dry
        rule(.3, 2, -2, .1, "capstone_desert", "126_striped_fins", "oasis_desert", "108_ring_mountains",
                "deep_meanders", "103_amphitheatre_of_spires", "109_branching_canyons");
        rule(.2, 2, -2, .2, "106_flatiron_blades", "119_twin_mesas", "saved_stacked_and_balanced_stones");
        // green country
        rule(-.45, .55, -.35, 2, "rolling_highlands", "sleeping_giant", "world_stump", "ammonite_ridge", "hanging_crag");
        rule(-.45, .3, -2, .3, "giant_cairns");
        rule(-.15, .55, -.2, 2, "111_stair_pyramid");
        rule(-.45, .55, -.2, 2, "124_walled_basin", "120_skylight_cavern", "bridge_valley");
        rule(-.45, .55, -.1, 2, "great_fall");
        rule(-.15, .55, -.1, 2, "tree_hall");
        rule(-.45, -.15, .1, 2, "giant_footprint"); // spruce country
        rule(-.15, 2, -2, 2, "fallen_colossi");
        rule(.0, 2, .1, 2, "stone_pillars", "karst_and_sinkhole");
        rule(.2, 2, .0, 2, "105_sky_table_tepui");
        // gates, stones and the ring
        rule(-.45, .55, -.35, 2, "fallen_torii", "torii_path", "standing_stones");
        rule(-.15, .55, -2, 2, "ring_island");
        // mountains
        rule(-2, .2, -2, 2, "113_horn_peak", "alpine_valley", "128_great_massif");
        rule(-.45, .55, -.35, 2, "granite_spires", "window_mountain", "split_mountain", "dragon_spine_ridge",
                "115_leaning_mountain", "107_ledge_wall");
    }

    private LandformRules() {
    }

    private static void rule(double cold, double hot, double dry, double wet, String... names) {
        for (String name : names) RULES.put(name, new Rule(cold, hot, dry, wet));
    }

    /** The rule for a scene id: named exactly, or without its seed suffix. */
    static Rule of(String id) {
        Rule rule = RULES.get(id);
        if (rule == null) rule = RULES.get(id.substring(0, id.lastIndexOf('_')));
        if (rule == null) throw new IllegalStateException("No placement rule for scene " + id);
        return rule;
    }
}
