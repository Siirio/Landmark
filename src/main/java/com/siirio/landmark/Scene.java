package com.siirio.landmark;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.InflaterInputStream;

/** One baked preview scene: 224x224 voxel columns stored as (material, length) runs. Immutable once loaded. */
final class Scene {
    static final int N = 224;
    /** The preview's bare dead trees; left out of the world. */
    private static final byte DEAD_WOOD = 44;
    private static final Map<String, Scene> LOADED = new ConcurrentHashMap<>();
    static final Index INDEX = Index.read();

    record Index(List<String> overworld, List<String> cave, List<String> nether, List<String> end, String arena,
                 Map<String, String> biomes) {
        static Index read() {
            try (InputStream in = open("index.json")) {
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                return new Index(list(json, "overworld"), list(json, "cave"), list(json, "nether"), list(json, "end"),
                        json.get("arena").getAsString(), biomes(json.getAsJsonObject("biomes")));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        /** Each scene's biome, and the ice roads', which are baked apart from the scenes. */
        private static Map<String, String> biomes(JsonObject json) {
            Map<String, String> out = new java.util.HashMap<>();
            json.entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
            out.put(IceRoads.BIOME, IceRoads.BIOME);
            return Map.copyOf(out);
        }

        private static List<String> list(JsonObject json, String key) {
            List<String> out = new ArrayList<>();
            json.getAsJsonArray(key).forEach(e -> out.add(e.getAsString()));
            return List.copyOf(out);
        }
    }

    private final byte[] data;
    private final int[] offset = new int[N * N];

    private Scene(byte[] data) {
        this.data = data;
        for (int i = 0, p = 0; i < offset.length; i++) {
            offset[i] = p;
            p += 2 + 2 * runs(p);
        }
    }

    static Scene get(String id) {
        return LOADED.computeIfAbsent(id, key -> {
            try (InputStream in = new InflaterInputStream(open(key + ".bin"))) {
                return new Scene(in.readAllBytes());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private static InputStream open(String name) {
        InputStream in = Scene.class.getResourceAsStream("/data/landmark/scenes/" + name);
        if (in == null) throw new IllegalStateException("Missing scene file " + name);
        return in;
    }

    private int runs(int p) {
        return (data[p] & 255) | (data[p + 1] & 255) << 8;
    }

    /** False where the preview has no voxel at all in the column, or outside the scene. */
    boolean has(int x, int z) {
        return x >= 0 && z >= 0 && x < N && z < N && runs(offset[x + N * z]) > 0;
    }

    /** Writes the voxel column into {@code out} (length N, zero = air). Coordinates are clamped to the scene. */
    void column(int x, int z, byte[] out) {
        x = Math.max(0, Math.min(N - 1, x));
        z = Math.max(0, Math.min(N - 1, z));
        int p = offset[x + N * z];
        int count = runs(p);
        p += 2;
        int y = 0;
        for (int i = 0; i < count; i++, p += 2) {
            int end = Math.min(N, y + (data[p + 1] & 255));
            java.util.Arrays.fill(out, y, end, data[p] == DEAD_WOOD ? 0 : data[p]);
            y = end;
        }
        java.util.Arrays.fill(out, y, N, (byte) 0);
        // gravel and sand over a void would fall at the first touch and take a bridge's deck with them
        for (int v = 1; v < N; v++) {
            if (out[v - 1] != 0 && out[v - 1] != 8) continue;
            if (out[v] == 20 || out[v] == 98) out[v] = 4;
            else if (out[v] == 7) out[v] = 5;
        }
    }
}
