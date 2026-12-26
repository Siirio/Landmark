// Our climate biomes. This table is the single source: it writes the biome JSON, the selection table the mod reads
// (data/landmark/variants.json), tags, names, decorations and the dyed leaf assets.
// Usage: node bake/biomes.mjs                      (from anywhere; bake.mjs imports it)
//        node bake/biomes.mjs --surface <file>     (adds the variants to the surface rules of a built noise settings)
import { readFileSync, writeFileSync, mkdirSync, rmSync, readdirSync, existsSync } from 'node:fs';

// Vanilla 1.20.1 values of the base biomes and one global feature order per decoration step. A biome whose lists
// follow that order can never cause "Feature order cycle".
const VANILLA = JSON.parse(readFileSync(new URL('./vanilla.json', import.meta.url), 'utf8'));
const res = new URL('../src/main/resources/', import.meta.url);

// ---- decorations of our own: vanilla features with vanilla blocks ----
const state = (name, Properties) => ({ Name: 'minecraft:' + name, ...(Properties && { Properties }) });
const provider = blocks => blocks.length === 1 ? { type: 'minecraft:simple_state_provider', state: state(...blocks[0]) }
  : { type: 'minecraft:weighted_state_provider', entries: blocks.map(b => ({ data: state(...b), weight: 1 })) };
const top = map => ({ type: 'minecraft:heightmap', heightmap: map });
const spread = (first, map, ...more) => [first, { type: 'minecraft:in_square' }, top(map), ...more, { type: 'minecraft:biome' }];
const count = n => ({ type: 'minecraft:count', count: n });
const rarity = n => ({ type: 'minecraft:rarity_filter', chance: n });
const patch = (first, tries, ...blocks) => ({ step: 9, feature: { type: 'minecraft:random_patch', config: {
  tries, xz_spread: 7, y_spread: 3, feature: { feature: { type: 'minecraft:simple_block', config: { to_place: provider(blocks) } },
    placement: [{ type: 'minecraft:block_predicate_filter', predicate: { type: 'minecraft:matching_blocks', blocks: 'minecraft:air' } }] } } },
  placement: spread(first, 'MOTION_BLOCKING') });
const petals = ['pink_petals', { facing: 'north', flower_amount: '4' }];
// the order of this object is the order inside every biome
const DECO = {
  azalea: patch(count(1), 12, ['azalea'], ['flowering_azalea']),
  ferns: patch(count(3), 64, ['fern'], ['fern'], ['large_fern']),
  lavender: patch(count(4), 96, ['allium'], ['allium'], ['lilac']),
  bluebells: patch(count(4), 96, ['blue_orchid'], ['cornflower']),
  poppies: patch(count(3), 96, ['poppy'], ['poppy'], ['orange_tulip']),
  tulips: patch(count(3), 80, ['red_tulip'], ['orange_tulip'], ['white_tulip'], ['pink_tulip']),
  gentians: patch(count(3), 80, ['cornflower'], ['azure_bluet']),
  daisies: patch(count(3), 80, ['oxeye_daisy'], ['lily_of_the_valley'], ['azure_bluet']),
  gold_flowers: patch(count(3), 80, ['dandelion']),
  orchids: patch(count(3), 64, ['blue_orchid'], ['allium'], ['pink_tulip']),
  roses: patch(rarity(2), 40, ['rose_bush'], ['peony']),
  petals: patch(count(3), 96, petals),
  amber_flowers: patch(count(3), 80, ['orange_tulip'], ['orange_tulip'], ['dandelion']),
  field_flowers: patch(count(5), 96, ['dandelion'], ['azure_bluet'], ['cornflower'], ['allium'], ['oxeye_daisy']),
  crystal_grotto: { step: 9, feature: { type: 'landmark:crystal_grotto', config: {} }, placement: [] },
};

// ---- the biomes ----
// base: the vanilla biome it replaces. t/h/e: temperature, humidity and erosion it may appear at.
// c: grass, foliage, water, sky. trees: [gap, bushes per tree, {species: weight}, dyed leaves].
// great: one huge tree standing alone every so often, or 'isles' for the bonsai islets (see ForestFeature).
// add: features (vanilla names or DECO keys). drop: vanilla feature prefixes. mobs: [type, weight, min, max].
const B = (id, en, ru, base, o) => ({ id, en, ru, base, add: [], drop: [], mobs: [], ...o });
const DYE = { jacaranda: 0x9B6BD6, crimson: 0xB3262E, silver: 0xA9C9B4, amber: 0xF0C23A, larch: 0xC9A227 };
const AUTUMN = { ember_crags: 0xD9822E };
const T = (gap, bushes, species, dye, great) => ({ gap, bushes, species, dye, great });
const BIOMES = [
  B('lavender_fields', 'Lavender Fields', 'Лавандовые поля', 'plains', { h: [-1, .1], c: [0x93B04F, 0x7FA34A, 0x4C8FD0, 0x8FB4F5],
    trees: T(60, .4, { cypress: 3, oak: 1 }), add: ['lavender'], mobs: [['horse', 6, 2, 5]] }),
  B('golden_steppe', 'Golden Steppe', 'Золотая степь', 'plains', { t: [-.15, 1], h: [-1, .1], c: [0xCDB84E, 0xB5A23F, 0x4F93B8, 0x9CC2EE],
    trees: T(70, .3, { stone_pine: 1 }), add: ['gold_flowers', 'patch_grass_savanna'], mobs: [['horse', 8, 2, 6], ['donkey', 2, 1, 3]] }),
  B('wildflower_downs', 'Wildflower Downs', 'Цветущие холмы', 'plains', { h: [-.2, 1], c: [0x6FBF45, 0x5AA83A, 0x35A0D6, 0x7FB0FF],
    trees: T(40, .9, { aspen: 2, oak: 1 }), add: ['poppies', 'daisies', 'tulips', 'flower_meadow'], mobs: [['rabbit', 6, 2, 3]] }),
  B('highland_heath', 'Highland Heath', 'Вересковая пустошь', 'plains', { t: [-1, .2], c: [0x8A9457, 0x6F7F45, 0x3E6E8E, 0x93A9C9],
    trees: T(64, 1, { wind_pine: 2 }), add: ['lavender', 'ferns'], mobs: [['fox', 5, 1, 2]] }),
  B('frost_barrens', 'Frost Barrens', 'Морозная пустошь', 'snowy_plains', { h: [-1, 0], c: [0x8FA89A, 0x6E8A80, 0x3A66B0, 0xA9C4EC],
    add: ['ice_patch'], mobs: [['wolf', 6, 2, 4]] }),
  B('silver_tundra', 'Silver Tundra', 'Серебряная тундра', 'snowy_plains', { h: [-.2, 1], c: [0x9DBBA8, 0x8FB5A5, 0x3F86C4, 0xBBD3F2],
    trees: T(24, .3, { aspen: 3, snowy_spruce: 1 }, 'silver'), mobs: [['fox', 6, 2, 3]] }),
  B('jacaranda_grove', 'Jacaranda Grove', 'Жакарандовая роща', 'forest', { t: [-.15, 1], h: [-1, .2], c: [0x7FB858, 0x62A046, 0x3FA9C9, 0x9DB6FF],
    trees: T(15, .6, { oak: 3, cherry: 2 }, 'jacaranda'), add: ['lavender', 'petals'], mobs: [['bee', 4, 1, 3]] }),
  B('amber_woods', 'Amber Woods', 'Янтарный лес', 'forest', { t: [-1, .3], c: [0xA8A845, 0xC09A30, 0x3D7F9E, 0x9FBBE8],
    trees: T(10, .9, { maple: 5, aspen: 2, oak: 1 }, 'amber'), add: ['patch_pumpkin', 'brown_mushroom_taiga'], mobs: [['fox', 6, 1, 2]] }),
  B('crimson_wildwood', 'Crimson Wildwood', 'Багряная чаща', 'forest', { h: [-.1, 1], c: [0x7E9440, 0x8C3A2E, 0x356A86, 0x92A6D8],
    trees: T(11, 1.2, { maple: 5, twisted_oak: 1 }, 'crimson'), add: ['ferns'], mobs: [['wolf', 6, 2, 4]] }),
  B('mossy_oakwood', 'Mossy Oakwood', 'Мшистая дубрава', 'forest', { h: [0, 1], c: [0x4F9440, 0x3F7F33, 0x2F8F7A, 0x7CA7E8],
    trees: T(11, 1.6, { oak: 6 }), add: ['azalea', 'ferns'], mobs: [['frog', 4, 2, 4]] }),
  B('ancient_forest', 'Ancient Forest', 'Древний лес', 'forest', { c: [0x5E9440, 0x4A8030, 0x2F7F7A, 0x86ADE4],
    trees: T(19, 1.4, { grand_oak: 5, split_oak: 2 }), add: ['ferns'], mobs: [['wolf', 4, 2, 4]] }),
  B('ember_crags', 'Ember Crags', 'Огненные скалы', 'forest', { c: [0xC7983C, 0xD9642A, 0x3FA6B8, 0xA2C4EE],
    trees: T(13, 0, { autumn_birch: 5, crag_tree: 2.5, golden_tree: 1, crag: .35 }), add: ['amber_flowers', 'patch_pumpkin'], mobs: [['fox', 6, 1, 3]] }),
  B('bluebell_wood', 'Bluebell Wood', 'Колокольчиковый лес', 'flower_forest', { c: [0x66B850, 0x55A042, 0x3B8FE0, 0x86B2FF],
    trees: T(14, .3, { tall_birch: 4, aspen: 2 }), add: ['bluebells', 'daisies'], drop: ['forest_flowers'], mobs: [['rabbit', 8, 2, 4]] }),
  B('golden_aspen', 'Golden Aspen Forest', 'Золотой осинник', 'birch_forest', { t: [-1, .25], c: [0xAFBE52, 0xD8B52E, 0x4488B0, 0xA4C3F0],
    trees: T(7, .4, { aspen: 7 }, 'amber'), add: ['gold_flowers', 'ferns'] }),
  B('silverleaf_woods', 'Silverleaf Woods', 'Сребролистный лес', 'birch_forest', { h: [-.1, 1], c: [0x86B488, 0x97C0AA, 0x46A6B4, 0xB0CCF5],
    trees: T(9, .5, { tall_birch: 4, young_birch: 2, aspen: 2 }, 'silver'), add: ['daisies'] }),
  B('blossom_birch', 'Blossom Birch Wood', 'Цветущий березняк', 'birch_forest', { c: [0x8FCB6A, 0xE8A8C4, 0x5DB7EF, 0xB4BEFF],
    trees: T(9, .3, { tall_birch: 5, young_birch: 2 }, 'cherry'), add: ['daisies'], mobs: [['bee', 5, 1, 3]] }),
  B('gloom_hollow', 'Gloom Hollow', 'Сумрачная лощина', 'dark_forest', { h: [0, 1], c: [0x45613A, 0x33502E, 0x3A4F55, 0x6E7FA0],
    trees: T(11, 1, { mushroom: 3, twisted_oak: 3 }), add: ['brown_mushroom_old_growth', 'red_mushroom_old_growth'], mobs: [['frog', 3, 1, 3]] }),
  B('jacaranda_gloom', 'Violet Thicket', 'Фиолетовая чаща', 'dark_forest', { h: [-1, .4], c: [0x5A7A4A, 0x5C4C8C, 0x4E5FA8, 0x8E8ED8],
    trees: T(10, 1, { twisted_oak: 5, willow: 1 }, 'jacaranda'), add: ['lavender', 'ferns'] }),
  B('blue_spruce_taiga', 'Blue Spruce Taiga', 'Голубая тайга', 'taiga', { c: [0x6E9C7A, 0x4F8A80, 0x2F6FA8, 0x8AB0E8],
    trees: T(9, .4, { tall_spruce: 6 }), add: ['ferns'], mobs: [['wolf', 6, 3, 4]] }),
  // never drawn by climate roll: Variants lays it along rivers
  B('travertine_coast', 'Travertine Terraces', 'Травертиновые террасы', 'beach', { t: [9, 9], c: [0x8DB360, 0x6FA64A, 0x3FC6C0, 0x8FBEF0] }),
  B('exposed_rabbit_holes', 'Exposed Rabbit Holes', 'Открытые кроличьи норы', 'forest', { t: [9, 9], c: [0x79B04E, 0x55913A, 0x3F76E4, 0x86AEF5],
    trees: T(14, .5, { oak: 3 }), mobs: [['rabbit', 12, 2, 4]] }),
  // never drawn by climate roll: Variants lays it on the bare level field Stones shapes
  B('standing_stones', 'Standing Stones', 'Стоячие камни', 'plains', { t: [9, 9], c: [0x8DB360, 0x77AB2F, 0x3F76E4, 0x86AEF5], bare: true }),
  B('waterside_taiga', 'Waterside Taiga', 'Приречная тайга', 'taiga', { t: [9, 9], c: [0x5F9C50, 0x2F6B45, 0x2F5FA0, 0x93B0DC],
    trees: T(9, .9, { tall_spruce: 7, redwood: 1 }), add: ['ferns'], mobs: [['wolf', 4, 2, 4], ['fox', 4, 1, 2]] }),
  B('tall_spruce_forest', 'Tall Spruce Forest', 'Высокий ельник', 'taiga', { c: [0x5E8F4A, 0x2F5E3C, 0x2F6FA8, 0x93B0DC],
    trees: T(6, 0, { umbrella_spruce: 1 }), add: ['ferns'], mobs: [['wolf', 4, 2, 4], ['fox', 4, 1, 2]] }),
  // bamboo and lanes are laid by BambooRoads, not by the tree mix
  B('bamboo_roads', 'Bamboo Roads', 'Бамбуковые тропы', 'forest', { t: [-.15, .55], h: [-.1, 1], c: [0x7DB04A, 0x5E9A38, 0x3F9FB0, 0x8FBEF0],
    trees: T(1000, 0, {}), add: ['ferns'], drop: ['forest_flowers', 'flower_default'], mobs: [['panda', 4, 1, 2]] }),
  B('larch_highland', 'Larch Highland', 'Лиственничное нагорье', 'taiga', { e: [-1, .1], c: [0x9CA24C, 0xBF9427, 0x358A9C, 0x9EC0EE],
    trees: T(13, .5, { tall_spruce: 5, wind_pine: 1 }, 'larch'), add: ['gentians'], mobs: [['goat', 4, 1, 3]] }),
  B('cedar_cathedral', 'Cedar Cathedral', 'Кедровый собор', 'old_growth_pine_taiga', { c: [0x5C8A3E, 0x3E6E38, 0x2E7C78, 0x84A8DC],
    trees: T(16, 2, { redwood: 6, cypress: 2 }), add: ['ferns'] }),
  B('cypress_vale', 'Cypress Vale', 'Кипарисовая долина', 'old_growth_spruce_taiga', { c: [0x749A54, 0x3F6F48, 0x2F9AA6, 0x93B8F0],
    trees: T(9, .6, { cypress: 6, stone_pine: 1 }), add: ['daisies'] }),
  B('frosted_silver_forest', 'Frosted Silver Forest', 'Серебряный зимний лес', 'snowy_taiga', { c: [0x8CAE9C, 0x9CC4B8, 0x3C5FB8, 0xB4CCF4],
    trees: T(10, .2, { snowy_spruce: 4, tall_spruce: 2, aspen: 2 }, 'silver'), mobs: [['fox', 8, 2, 3]] }),
  B('emerald_rainforest', 'Emerald Rainforest', 'Изумрудные джунгли', 'jungle', { h: [.1, 1], c: [0x2FBF3A, 0x17A52C, 0x1FB59A, 0x6FB6FF],
    trees: T(9, 2.5, { kapok: 3, vine_tree: 4 }), add: ['ferns', 'azalea'], mobs: [['parrot', 30, 1, 2], ['frog', 4, 2, 4]] }),
  B('orchid_jungle', 'Orchid Jungle', 'Орхидейные джунгли', 'jungle', { c: [0x55C94A, 0x3DB548, 0x2AC3C9, 0x8FB0FF],
    trees: T(13, 1.5, { kapok: 2, vine_tree: 3, palm: 2, weeping_cherry: 1 }), add: ['orchids', 'roses', 'patch_melon'], mobs: [['parrot', 30, 1, 2], ['ocelot', 4, 1, 2]] }),
  B('palm_lowland', 'Palm Lowland', 'Пальмовая низина', 'sparse_jungle', { c: [0x9CC843, 0x6DB92E, 0x22B8C0, 0x86C4FF],
    trees: T(19, 1.2, { palm: 6, vine_tree: 1 }), add: ['tulips', 'patch_melon_sparse'], mobs: [['chicken', 10, 2, 4]] }),
  B('golden_savanna', 'Golden Savanna', 'Золотая саванна', 'savanna', { h: [-1, -.1], c: [0xD3B94A, 0xA9A23A, 0x4C9A8E, 0x9BC3F0],
    trees: T(36, .6, { acacia: 5, baobab: 1 }), add: ['gold_flowers'], mobs: [['horse', 4, 2, 6], ['llama', 3, 2, 4]] }),
  B('crimson_savanna', 'Crimson Savanna', 'Багряная саванна', 'savanna', { c: [0xC28A45, 0xA8442E, 0x3F8A9A, 0xC3B3E0],
    trees: T(28, .8, { acacia: 4, stone_pine: 2 }, 'crimson'), add: ['poppies'] }),
  B('baobab_plateau', 'Baobab Plateau', 'Баобабовое плато', 'savanna_plateau', { c: [0xB9B055, 0x8C9A34, 0x3A9DB0, 0x90BCF2],
    trees: T(30, .5, { baobab: 4, acacia: 2 }), mobs: [['llama', 8, 2, 4]] }),
  B('thorn_scrub', 'Thorn Scrub', 'Колючие заросли', 'windswept_savanna', { c: [0xA59A55, 0x7F7F3A, 0x50807A, 0xB7C2DA],
    trees: T(22, 2.5, { acacia: 2 }), add: ['patch_berry_common'] }),
  B('desert_scrub', 'Desert Scrub', 'Пустынные заросли', 'desert', { h: [-.2, 1], c: [0xB0A75A, 0x8C9440, 0x3AA6B0, 0x9CC8F0],
    trees: T(46, 1.4, { palm: 1 }), mobs: [['rabbit', 6, 2, 3]] }),
  B('dune_sea', 'Dune Sea', 'Море дюн', 'desert', { h: [-1, 0], c: [0xC9B86A, 0xAAA04C, 0x2FB8B8, 0xE6CFA4],
    drop: ['patch_sugar_cane', 'patch_pumpkin'], mobs: [['rabbit', 3, 2, 3]] }),
  B('painted_mesa', 'Painted Mesa', 'Расписные столовые горы', 'badlands', { c: [0xB7834A, 0x99702F, 0x3F9C9A, 0xD9B8D0],
    add: [] }),
  B('juniper_mesa', 'Juniper Mesa', 'Можжевеловая меса', 'wooded_badlands', { c: [0x9C9A52, 0x4F7A62, 0x3E86A0, 0xA8BEE8],
    add: [] }),
  B('willow_mire', 'Willow Mire', 'Ивовая топь', 'swamp', { t: [-.45, .55], c: [0x6F8F42, 0x8AA040, 0x4F7A4A, 0x8FA8B8],
    trees: T(15, 1.4, { willow: 6 }, 'silver'), add: ['bluebells', 'ferns'], mobs: [['frog', 12, 2, 5]] }),
  B('blackwater_bog', 'Blackwater Bog', 'Чёрное болото', 'swamp', { c: [0x57603A, 0x4C5A2C, 0x23262B, 0x76808E],
    trees: T(20, 1, { twisted_oak: 2, mushroom: 1 }), mobs: [['frog', 10, 2, 4]] }),
  B('turquoise_mangroves', 'Turquoise Mangroves', 'Бирюзовые мангры', 'mangrove_swamp', { c: [0x63C25A, 0x3FAE4C, 0x23C7B4, 0x86C8F6],
    trees: T(11, .4, { mangrove: 8, palm: 1 }), add: ['orchids'], mobs: [['frog', 10, 2, 5]] }),
  B('palm_coast', 'Palm Coast', 'Пальмовый берег', 'beach', { t: [-.15, 1], c: [0x8CCB4A, 0x56B536, 0x20C0CC, 0x7FC2FF],
    trees: T(22, 0, { palm: 1 }), mobs: [['turtle', 5, 2, 5]] }),
  B('alpine_meadow', 'Alpine Meadow', 'Альпийский луг', 'meadow', { c: [0x72BE62, 0x4E9A50, 0x2FA8E8, 0x76A8FF],
    trees: T(46, .5, { cypress: 2, tall_spruce: 1 }), add: ['gentians', 'daisies'], mobs: [['goat', 3, 1, 3]] }),
  B('tulip_meadow', 'Tulip Meadow', 'Тюльпановый луг', 'meadow', { t: [-.15, 1], c: [0x80C456, 0x66A845, 0x3C93D8, 0xA6C4FF],
    trees: T(50, .5, { cherry: 1, aspen: 1 }), add: ['tulips', 'roses', 'poppies'], mobs: [['bee', 5, 1, 3]] }),
  B('granite_moor', 'Stony Moor', 'Каменистый вересняк', 'windswept_hills', { c: [0x7F8C55, 0x60743F, 0x3A6480, 0x98ACC8],
    trees: T(30, 1, { wind_pine: 3 }), add: ['lavender'], mobs: [['goat', 5, 1, 3]] }),
  B('stone_pine_heights', 'Stone Pine Heights', 'Пиниевые высоты', 'windswept_forest', { c: [0x86A04E, 0x4C7C3C, 0x2F8CA0, 0x9CBEEC],
    trees: T(14, .8, { stone_pine: 6, wind_pine: 2 }), add: ['ferns'] }),
  B('plum_blossom_vale', 'Plum Blossom Vale', 'Сливовая долина', 'cherry_grove', { c: [0x9FCB6A, 0x80B455, 0x6FC0E8, 0xB8B4FF],
    trees: T(16, .3, { cherry: 4, weeping_cherry: 3 }, 'jacaranda'), add: ['petals', 'daisies'], mobs: [['bee', 5, 1, 3]] }),
  B('frozen_larch_grove', 'Frozen Larch Grove', 'Замёрзшая лиственничная роща', 'grove', { c: [0x93A584, 0xC0A24A, 0x3F6CC0, 0xC2CFEA],
    trees: T(11, 0, { snowy_spruce: 2, tall_spruce: 3 }, 'larch'), add: [] }),
  B('lichen_crags', 'Lichen Crags', 'Лишайниковые утёсы', 'stony_peaks', { c: [0x8FA35C, 0x748A44, 0x3F90A8, 0xA2B8DA],
    mobs: [['goat', 6, 1, 3]] }),
  B('coral_lagoon', 'Coral Lagoon', 'Коралловая лагуна', 'warm_ocean', { c: [0x7FC850, 0x55B83C, 0x18D8D0, 0x80CCFF] }),
  B('turquoise_shallows', 'Turquoise Shallows', 'Бирюзовое мелководье', 'lukewarm_ocean', { c: [0x86C45A, 0x5FAE44, 0x22B4C8, 0x84C0FA] }),
  B('jade_sea', 'Jade Sea', 'Нефритовое море', 'ocean', { c: [0x6FAA5A, 0x4F9446, 0x1F8F78, 0x86B8D8], add: ['kelp_warm'], drop: ['kelp_cold'] }),
  B('steel_sea', 'Steel Sea', 'Стальное море', 'cold_ocean', { c: [0x7A9A78, 0x5F8264, 0x2C4A78, 0x8E9DB8], mobs: [['polar_bear', 1, 1, 1]] }),
  B('emerald_river', 'Emerald River', 'Изумрудная река', 'river', { t: [-.15, 1], c: [0x62B84C, 0x48A23A, 0x14A88C, 0x88BCFA],
    add: ['bluebells'], mobs: [['frog', 6, 1, 3]] }),
  B('glacier_melt_river', 'Meltwater River', 'Талая река', 'river', { t: [-1, -.15], c: [0x86A890, 0x6C9280, 0x6FD0E0, 0xB2CBF0],
    add: [] }),
  B('bonsai_isles', 'Bonsai Isles', 'Бонсай-острова', 'lukewarm_ocean', { c: [0x7DBA4C, 0x9AD45E, 0x2BC4B4, 0x93CCF4],
    trees: T(1000, 0, {}, undefined, 'isles'), drop: ['seagrass', 'kelp'] }),
  B('windswept_shore', 'Windswept Shore', 'Ветровой берег', 'beach', { t: [-.45, 1], c: [0x8FB95A, 0x6FAE3E, 0x2FA8C4, 0x94BDEE],
    trees: T(24, 0, { sway: 9, shore_rock: 1 }) }),
  B('kyonite', 'Kyonite', 'Кионит', 'snowy_plains', { c: [0x86B39A, 0x6F9CC4, 0x4A8FE0, 0xA8C8FF],
    trees: T(48, 0, { frost_small: 1 }, undefined, 'frost_great'), add: ['daisies'] }),
  B('lilac_field', 'Lilac Field', 'Лиловое поле', 'plains', { e: [.3, 1], c: [0x86C25C, 0x6CAA4A, 0x5AA0D8, 0xB7B4FF],
    trees: T(1000, 0, {}, undefined, 'jacaranda'), add: ['field_flowers'], drop: ['patch_sugar_cane', 'patch_pumpkin'] }),
  B('crystal_grotto', 'Crystal Mushroom Cave', 'Аметистовая грибница', 'lush_caves', { c: [0x7DA85A, 0x6F9A4C, 0x6C7FE0, 0x9A8CD8],
    add: ['crystal_grotto'], drop: ['lush_caves', 'cave_vines', 'classic_vines', 'rooted_azalea', 'spore_blossom'] }),
];

// ---- writing ----
const json = (path, value) => {
  const url = new URL(path, res);
  mkdirSync(new URL('./', url), { recursive: true });
  writeFileSync(url, JSON.stringify(value, null, 1) + '\n');
};
const read = (path, fallback) => existsSync(new URL(path, res)) ? JSON.parse(readFileSync(new URL(path, res), 'utf8')) : fallback;

function surface(file) {
  const byBase = {};
  for (const b of BIOMES) (byBase['minecraft:' + b.base] ??= []).push('landmark:' + b.id);
  const settings = JSON.parse(readFileSync(file, 'utf8'));
  (function walk(node) {
    if (!node || typeof node !== 'object') return;
    if (node.type === 'minecraft:biome') {
      const list = [node.biome_is].flat();
      node.biome_is = [...new Set([...list, ...list.flatMap(id => byBase[id] ?? [])])];
    }
    Object.values(node).forEach(walk);
  })(settings.surface_rule);
  writeFileSync(file, JSON.stringify(settings));
}

function write() {
  const step = new Map(), rank = new Map();
  VANILLA.order.forEach((list, s) => list.forEach((id, i) => { step.set(id, s); rank.set(id, i); }));
  Object.entries(DECO).forEach(([name, d], i) => { step.set('landmark:deco_' + name, d.step); rank.set('landmark:deco_' + name, 10000 + i); });
  const featureId = name => DECO[name] ? 'landmark:deco_' + name : 'minecraft:' + name;

  for (const dir of ['configured_feature', 'placed_feature']) {
    const url = new URL(`data/landmark/worldgen/${dir}/`, res);
    mkdirSync(url, { recursive: true });
    for (const f of readdirSync(url)) if (f.startsWith('deco_')) rmSync(new URL(f, url));
  }
  for (const [name, d] of Object.entries(DECO)) {
    json(`data/landmark/worldgen/configured_feature/deco_${name}.json`, d.feature);
    json(`data/landmark/worldgen/placed_feature/deco_${name}.json`, { feature: 'landmark:deco_' + name, placement: d.placement });
  }

  // trees come from the forest feature, so vanilla's are dropped
  const TREES = ['trees_', 'birch_tall', 'dark_forest_vegetation', 'mushroom_island_vegetation', 'bamboo_vegetation'];
  const tags = {};
  for (const b of BIOMES) {
    const base = VANILLA.biomes[b.base];
    if (!base) throw new Error('no vanilla data for ' + b.base);
    const dropped = [...TREES, ...b.drop];
    const features = VANILLA.order.map(() => new Set());
    base.features.forEach((list, s) => [list].flat().forEach(id => {
      if (!dropped.some(p => id.startsWith('minecraft:' + p))) features[s].add(id);
    }));
    for (const name of b.add) {
      const id = featureId(name);
      if (!step.has(id)) throw new Error('unknown feature ' + name);
      features[step.get(id)].add(id);
    }
    // bare ground: no lakes, plants or snow cover; ores and caves stay
    if (b.bare) for (const step of [1, 9, 10]) features[step]?.clear();
    const [grass, foliage, water, sky] = b.c;
    const channel = (c, f) => [16, 8, 0].reduce((out, k) => out | Math.min(255, f(c >> k & 255) | 0) << k, 0);
    // vanilla oak leaves take the foliage colour, so a dyed biome carries its dye there
    const leafColor = DYE[b.trees?.dye] ?? AUTUMN[b.id] ?? foliage;
    const effects = { ...base.effects, grass_color: grass, foliage_color: leafColor, water_color: water, sky_color: sky,
      water_fog_color: channel(water, v => v * .45), fog_color: channel(sky, v => v + (255 - v) * .55) };
    delete effects.grass_color_modifier;
    const spawners = structuredClone(base.spawners);
    for (const [type, weight, minCount, maxCount] of b.mobs) (spawners.creature ??= []).push({ type: 'minecraft:' + type, weight, minCount, maxCount });
    json(`data/landmark/worldgen/biome/${b.id}.json`, {
      has_precipitation: base.has_precipitation, temperature: base.temperature, downfall: base.downfall, effects,
      spawners, spawn_costs: base.spawn_costs, carvers: base.carvers,
      features: features.map(set => [...set].sort((x, y) => rank.get(x) - rank.get(y))),
    });
    for (const tag of base.tags) if (!(b.bare && tag.includes('has_structure'))) (tags[tag] ??= []).push('landmark:' + b.id);
  }

  json('data/landmark/variants.json', BIOMES.map(({ id, base, t, h, e, trees }) => ({ id, base, t, h, e, trees })));

  const ours = new Set(BIOMES.map(b => 'landmark:' + b.id));
  const merge = (list, add) => [...list.filter(v => !ours.has(v.id ?? v)), ...add];
  for (const [tag, ids] of Object.entries(tags)) {
    const [ns, name] = tag.split(':'), path = `data/${ns}/tags/worldgen/biome/${name}.json`;
    json(path, { values: merge(read(path, { values: [] }).values, ids) });
  }

  const forests = 'data/landmark/forge/biome_modifier/add_forests.json', modifier = read(forests);
  modifier.biomes = merge(modifier.biomes, BIOMES.filter(b => b.trees).map(b => 'landmark:' + b.id));
  json(forests, modifier);

  const landforms = JSON.parse(readFileSync(new URL('./landmarks.json', import.meta.url), 'utf8'));
  for (const [i, lang] of ['en_us', 'ru_ru'].entries()) {
    const path = `assets/landmark/lang/${lang}.json`, names = read(path, {});
    for (const key of Object.keys(names)) if (key.startsWith('biome.landmark.')) delete names[key];
    for (const [id, pair] of Object.entries(landforms)) names['biome.landmark.' + id] = pair[i];
    for (const b of BIOMES) names['biome.landmark.' + b.id] = i ? b.ru : b.en;
    json(path, names);
  }

  console.log(BIOMES.length + ' climate biomes');
}

const at = process.argv.indexOf('--surface');
if (at >= 0) surface(process.argv[at + 1]);
else write();
