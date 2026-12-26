package com.siirio.landmark;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** config/landmark.toml: every landmark and climate biome can be switched off, and so can the beehives. */
public final class Settings {
    private static final Set<String> OFF = new HashSet<>();

    private Settings() {
    }

    /** Reads the file in the loader's config folder, writing it with everything on the first time. */
    public static void load(Path folder) {
        Path file = folder.resolve("landmark.toml");
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(folder);
                Files.writeString(file, defaults());
            }
            String table = "";
            for (String line : Files.readAllLines(file)) {
                line = line.trim();
                if (line.startsWith("[")) table = line.substring(1, line.length() - 1);
                else if (!line.startsWith("#") && line.matches("[a-z0-9_]+\\s*=\\s*false.*")) {
                    OFF.add(table + "." + line.substring(0, line.indexOf('=')).trim());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String defaults() throws IOException {
        StringBuilder text = new StringBuilder("# Changes apply to chunks generated afterwards.\n[trees]\n"
                + "# Bee nests hang on some oaks, birches, maples and cherries\nbeehives = true\n\n[landmarks]\n");
        Scene.INDEX.overworld().stream().map(Settings::name).distinct().sorted()
                .forEach(name -> text.append(name).append(" = true\n"));
        text.append("\n[biomes]\n");
        try (InputStream in = Settings.class.getResourceAsStream("/data/landmark/variants.json")) {
            for (var element : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                String id = element.getAsJsonObject().get("id").getAsString();
                if (id.startsWith("landmark:")) id = id.substring("landmark:".length());
                text.append(id).append(" = true\n");
            }
        }
        return text.toString();
    }

    /** A scene id without its seed suffix. */
    private static String name(String scene) {
        return scene.substring(0, scene.lastIndexOf('_'));
    }

    static boolean landmark(String scene) {
        return !OFF.contains("landmarks." + name(scene));
    }

    static boolean biome(String id) {
        return !OFF.contains("biomes." + id.substring(id.indexOf(':') + 1));
    }

    static boolean beehives() {
        return !OFF.contains("trees.beehives");
    }
}
