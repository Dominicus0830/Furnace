// 바이옴의 몹 스폰 설정(MobSpawnSettings): 종류별 목록(가중치·묶음 크기)·스폰 비용(에너지 예산·전하)·동물 생성 확률. biome_spawners-1.21.10.json 에서 읽는다.
package org.domi.furnace.server.entity.spawn;

import org.domi.furnace.api.GameVersion;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.RandomSource;

public final class BiomeSpawns {
    public record SpawnerData(String type, int weight, int minCount, int maxCount) {}

    public record SpawnCost(double energyBudget, double charge) {}

    private record Settings(float probability, Map<MobCategory, List<SpawnerData>> spawners, Map<String, SpawnCost> costs) {}

    private static final Map<String, Settings> BY_BIOME = new HashMap<>();
    /** 플러그인 바이옴(GameRegistryStore)의 설정 — 바닐라 표보다 먼저 본다. 플러그인이 꺼지면 빠진다. */
    private static final Map<String, Settings> CUSTOM = new java.util.concurrent.ConcurrentHashMap<>();

    /** 데이터 팩 바이옴의 설정(새 바이옴과 덮어쓴 바닐라 바이옴) — 바닐라 표보다 먼저 본다. */
    private static volatile Map<String, Settings> pack = Map.of();

    static {
        try (var in = org.domi.furnace.server.data.BuiltinResources.stream("entities/biome_spawners-" + GameVersion.RESOURCE_TAG + ".json")) {
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : root.entrySet()) {
                JsonObject b = e.getValue().getAsJsonObject();
                Map<MobCategory, List<SpawnerData>> spawners = new HashMap<>();
                for (var c : b.getAsJsonObject("spawners").entrySet()) {
                    List<SpawnerData> list = new ArrayList<>();
                    for (JsonElement el : (JsonArray) c.getValue()) {
                        JsonObject o = el.getAsJsonObject();
                        list.add(new SpawnerData(o.get("type").getAsString(), o.get("weight").getAsInt(), o.get("minCount").getAsInt(), o.get("maxCount").getAsInt()));
                    }
                    spawners.put(MobCategory.byKey(c.getKey()), list);
                }
                Map<String, SpawnCost> costs = new HashMap<>();
                for (var c : b.getAsJsonObject("costs").entrySet()) {
                    JsonObject o = c.getValue().getAsJsonObject();
                    costs.put(c.getKey(), new SpawnCost(o.get("energy_budget").getAsDouble(), o.get("charge").getAsDouble()));
                }
                BY_BIOME.put(e.getKey(), new Settings(b.get("prob").getAsFloat(), spawners, costs));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private BiomeSpawns() {}

    /** 어느 바이옴에서든 스폰 비용이 있는 종류({@link #mayHaveCost}). 표가 바뀔 때마다 다시 만든다. */
    private static volatile java.util.Set<String> costly = costlyTypes();

    private static java.util.Set<String> costlyTypes() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (var table : List.of(BY_BIOME, CUSTOM, pack)) for (Settings s : table.values()) out.addAll(s.costs().keySet());
        return java.util.Set.copyOf(out);
    }

    /** 이 종류에 스폰 비용이 있는 바이옴이 하나라도 있는가. 거짓이면 {@link #cost} 는 어느 바이옴에서든 null 이라 바이옴을 찾을 것도 없다. */
    public static boolean mayHaveCost(String type) { return costly.contains(type); }

    private static final Settings EMPTY = new Settings(0.1F, Map.of(), Map.of());

    private static Settings of(String biome) {
        if (biome == null) return EMPTY;
        Settings c = CUSTOM.get(biome);
        if (c != null) return c;
        Settings p = pack.get(biome);
        return p != null ? p : BY_BIOME.getOrDefault(biome, EMPTY);
    }

    /** 데이터 팩이 정의한 바이옴들(이름 → worldgen/biome JSON)의 스폰 설정으로 바꾼다. */
    public static void installPack(Map<String, JsonObject> biomes) {
        Map<String, Settings> out = new HashMap<>();
        biomes.forEach((name, b) -> out.put(name, settings(b)));
        pack = Map.copyOf(out);
        refreshCostly();
    }

    /** 읽을 수 있는 스폰 설정인지 본다(아니면 던진다). */
    public static void installable(JsonObject biome) { settings(biome); }

    /** 바닐라 MobSpawnSettings.CODEC: creature_spawn_probability(0.1) · spawners · spawn_costs. */
    private static Settings settings(JsonObject b) {
        Map<MobCategory, List<SpawnerData>> spawners = new HashMap<>();
        if (b.get("spawners") instanceof JsonObject all) {
            for (var c : all.entrySet()) {
                List<SpawnerData> list = new ArrayList<>();
                for (JsonElement el : c.getValue().getAsJsonArray()) {
                    JsonObject o = el.getAsJsonObject();
                    list.add(new SpawnerData(id(o.get("type").getAsString()), o.get("weight").getAsInt(), o.get("minCount").getAsInt(), o.get("maxCount").getAsInt()));
                }
                MobCategory category = MobCategory.byKey(c.getKey());
                if (category != null) spawners.put(category, List.copyOf(list));
            }
        }
        Map<String, SpawnCost> costs = new HashMap<>();
        if (b.get("spawn_costs") instanceof JsonObject all) {
            for (var c : all.entrySet()) {
                JsonObject o = c.getValue().getAsJsonObject();
                costs.put(id(c.getKey()), new SpawnCost(o.get("energy_budget").getAsDouble(), o.get("charge").getAsDouble()));
            }
        }
        return new Settings(b.has("creature_spawn_probability") ? b.get("creature_spawn_probability").getAsFloat() : 0.1F, spawners, costs);
    }

    private static String id(String s) { return s.indexOf(':') < 0 ? "minecraft:" + s : s; }

    /** 플러그인 바이옴의 스폰 설정을 정한다(다시 부르면 갈아 끼운다). 목록은 복사해 둔다. */
    public static void putCustom(String biome, float probability, Map<MobCategory, List<SpawnerData>> spawners, Map<String, SpawnCost> costs) {
        Map<MobCategory, List<SpawnerData>> copy = new HashMap<>();
        spawners.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        CUSTOM.put(biome, new Settings(probability, copy, Map.copyOf(costs)));
        refreshCostly();
    }

    public static void removeCustom(String biome) {
        CUSTOM.remove(biome);
        refreshCostly();
    }

    private static synchronized void refreshCostly() { costly = costlyTypes(); }

    public static float creatureSpawnProbability(String biome) { return of(biome).probability(); }

    public static List<SpawnerData> mobs(String biome, MobCategory category) { return of(biome).spawners().getOrDefault(category, List.of()); }

    public static SpawnCost cost(String biome, String type) { return of(biome).costs().get(type); }

    /** WeightedRandomList.getRandom: 가중치 합에서 nextInt 로 하나(빈 목록이면 난수 없이 null). */
    public static SpawnerData getRandom(List<SpawnerData> list, RandomSource random) {
        int total = 0;
        for (SpawnerData d : list) total += d.weight();
        if (total == 0) return null;
        int i = random.nextInt(total);
        for (SpawnerData d : list) {
            i -= d.weight();
            if (i < 0) return d;
        }
        return null;
    }
}
