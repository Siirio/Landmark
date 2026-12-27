package com.siirio.landmark;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** config/landmark.toml: every landmark and climate biome can be switched off, and so can the beehives. */
final class Settings {
    private static final Map<String, ForgeConfigSpec.BooleanValue> LANDMARKS = new HashMap<>();
    private static final Map<String, ForgeConfigSpec.BooleanValue> BIOMES = new HashMap<>();
    private static ForgeConfigSpec.BooleanValue beehives;

    private Settings() {
    }

    static void register() {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("Changes apply to chunks generated afterwards.").push("trees");
        beehives = builder.comment("Bee nests hang on some oaks, birches, maples and cherries").define("beehives", true);
        builder.pop().push("landmarks");
        Scene.INDEX.overworld().stream().map(Settings::name).distinct().sorted()
                .forEach(name -> LANDMARKS.put(name, builder.define(name, true)));
        LANDMARKS.put(IceRoads.BIOME, builder.define(IceRoads.BIOME, true));
        builder.pop().push("biomes");
        try (InputStream in = Settings.class.getResourceAsStream("/data/landmark/variants.json")) {
            for (var element : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                String id = element.getAsJsonObject().get("id").getAsString();
                BIOMES.put(id, builder.define(id, true));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        builder.pop();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, builder.build(), "landmark.toml");
    }

    /** A scene id without its seed suffix. */
    private static String name(String scene) {
        return scene.substring(0, scene.lastIndexOf('_'));
    }

    static boolean landmark(String scene) {
        var value = LANDMARKS.get(name(scene));
        return value == null || value.get();
    }

    static boolean biome(String id) {
        var value = BIOMES.get(id);
        return value == null || value.get();
    }

    static boolean beehives() {
        return beehives.get();
    }
}
