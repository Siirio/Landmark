# Landmark

Standalone Landmark terrain mod for Forge 1.20.1. The mod ID and resource namespace are `landmark`. It replaces Larion, Nullscape, Terralith and Oh The Biomes We've Gone; Nature's Spirit stays. New worlds only.

The mod icon is `src/main/resources/icon.png`.

## Build

`gradlew.bat build` with `JAVA_HOME` set to Java 17 and `node` on PATH. The jar is `build/libs/landmark-<version>.jar`.

## How it works

- `design/index.html` is the approved preview. `bake/bake.mjs` runs it and writes every accepted scene as voxel columns (1 voxel = 1 block)
- `Terrain` turns (seed, x, z) into one block column. It is pure, so chunk workers and LOD mods get the same result on any thread
- The terrain is a density function and a surface rule inside the vanilla noise generator, so Distant Horizons and Turbo for Distant Horizons read it
- Overworld: vanilla's offset, factor and jaggedness shape the land; a preview landform sits in some of the 640-block cells. Inside its 224x224 square it is the baked scene block for block, moved up or down as a whole; the land outside leans to meet its border. Columns without a voxel in the preview stay natural. Caves every 2048 blocks, also one voxel per block
- Trees: 9-10 block templates per built-in species (`data/landmark/trees.bin`, written by the preview page builder in `build/worldgen-preview/trees`), turned and mirrored; no roots, fallen logs or bushes; trees using vanilla trunk and foliage placers (saplings, other mods) get 10 heights and 3 crown widths
- The bark shapes drop themselves; a stonecutter cuts them from the log of their wood; crafting gives planks of their wood: stairs 3, slab 2, wall, fence and trapdoor 1. Under TreeChop they shrink like logs. Mushroom stem shapes keep their old drops
- Nether: Y 0..384. End: Y 0..384, sunken arena (twice the preview size) in the centre, islands from 1000 blocks out. Nether and End landmarks are one voxel per block
- Inside a landmark no other feature, carver, noise cave or surface structure places anything
- `SiteCheck`: a structure from any mod is not started where, anywhere under its rigid pieces, the land stands more than 10 blocks (16 where the structure shapes the land) above or below a floor, or a landmark is in the way
- Trees of vanilla biomes are replaced by `ForestFeature`; each chunk draws its own share of a tree, so trees can be wider than a feature may write



## Streams Reflowing

- Height queries are answered from the block column (`BaseHeightMixin`), without building a noise chunk
- In its config set `streamBiomeBlacklist` to include `landmark:*`, so no lake or stream source cuts into a landform; streams from outside still run through. New worlds only

## Ice roads

- Three boat race tracks (384x900, summit to finish line): `ice_roads`, `spike_run`, `big_drops`. `design/ice/*.html` are the approved previews; `bake/ice.mjs` writes their blocks and `IceRoads` pastes them
- At most one track per 4096-block region, only where the whole rectangle is cold inland country; the land within 160 blocks bends to meet it

## Finding places

- `/locate biome landmark:<name>` finds the nearest landform with that biome

## Land, caves and biomes

- `Land`: own continents, mountain chains, plateaus, islands and river valleys, with rock strata, scree, snow, beaches, boulders and moss. Its climate noises are `data/landmark/worldgen/density_function/`
- `Relief`: the lowland in regions about 900 blocks across: swells, hills, valleys, steps, rocky highland, strewn with knolls, buttes and hollows about every 150 blocks outside mountain country. Drainage rivers are designed in `DRAINAGE.md`, not built
- `Landforms`, `LandformRules` and `SiteFit`: a landform stands only where climate and water fit it and the natural land meets its border within 32 blocks at 75% of 60 points (ledge_wall and bridge_valley: 48 blocks at 65% and 50%; great_blue_hole may sink under a plain). About 28% of cells try to hold one, every cell in cold country, where few scenes may stand; over 64 seeds every side (N, E, S, W) has at least 3 within 6000 blocks of 0,0
- `Caves` and `cave*.json`: vanilla-style noise caves and underground rivers
- `bake/biomes.mjs` and `Variants`: 48 climate biomes beside the 11 landform biomes

## Not done

- Nothing was launched: generation speed, looks in game, DH and Turbo are unmeasured
- References to Terralith and Oh The Biomes We've Gone in other modules and pack configs are not repointed

Trees of Vinery, VanillaBackport, Blast from the Past, Wildscapes, Spawn and Beachparty grow Landmark's shapes from their own logs and leaves, from saplings and in the world.
