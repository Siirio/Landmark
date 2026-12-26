package com.siirio.landmark;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.GenerationStep;

public final class LandmarkFabric implements ModInitializer {
    @Override
    @SuppressWarnings("unchecked")
    public void onInitialize() {
        Settings.load(FabricLoader.getInstance().getConfigDir());
        for (var key : Landmark.REGISTRIES) {
            Registry<Object> registry = (Registry<Object>) BuiltInRegistries.REGISTRY.get(key.location());
            Landmark.register(key, (name, entry) -> Registry.register(registry,
                    ResourceLocation.fromNamespaceAndPath(Landmark.ID, name), entry.get()));
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> Landmark.commands(dispatcher));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> Landmark.server = server);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Landmark.stopped());
        // the same feature changes the other loaders read as biome modifiers
        for (String name : List.of("remove_vanilla_trees", "add_forests", "add_chorus", "add_strands")) biomes(name);
    }

    private static void biomes(String name) {
        JsonObject json;
        try (InputStream in = LandmarkFabric.class.getResourceAsStream("/landmark_biomes/" + name + ".json")) {
            json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Predicate<BiomeSelectionContext> where = context -> strings(json.get("biomes")).stream().anyMatch(biome ->
                biome.startsWith("#")
                        ? context.hasTag(TagKey.create(Registries.BIOME, ResourceLocation.parse(biome.substring(1))))
                        : context.getBiomeKey().location().equals(ResourceLocation.parse(biome)));
        boolean remove = json.get("type").getAsString().endsWith("remove_features");
        GenerationStep.Decoration step = GenerationStep.Decoration.valueOf(
                json.get(remove ? "steps" : "step").getAsString().toUpperCase(java.util.Locale.ROOT));
        BiomeModifications.create(ResourceLocation.fromNamespaceAndPath(Landmark.ID, name))
                .add(remove ? ModificationPhase.REMOVALS : ModificationPhase.ADDITIONS, where, context -> {
                    for (String feature : strings(json.get("features"))) {
                        var key = ResourceKey.create(Registries.PLACED_FEATURE, ResourceLocation.parse(feature));
                        if (remove) context.getGenerationSettings().removeFeature(step, key);
                        else context.getGenerationSettings().addFeature(step, key);
                    }
                });
    }

    private static List<String> strings(JsonElement value) {
        JsonArray array = value.isJsonArray() ? value.getAsJsonArray() : new JsonArray();
        if (!value.isJsonArray()) array.add(value);
        List<String> list = new ArrayList<>();
        array.forEach(element -> list.add(element.getAsString()));
        return list;
    }
}
