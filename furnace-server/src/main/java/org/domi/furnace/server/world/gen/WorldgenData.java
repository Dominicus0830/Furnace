// 바닐라 worldgen JSON 리소스를 Gson으로 로드하는 데이터 접근 계층
package org.domi.furnace.server.world.gen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.domi.furnace.server.data.ResourceId;

/**
 * 바닐라 worldgen JSON 을 클래스패스 리소스에서 지연 로드한다.
 * 디렉토리 열거 대신 id 별 on-demand 로드 방식을 사용한다.
 *
 * 지원 경로:
 *   density_function/<id-path>.json  (id = "minecraft:<id-path>")
 *   noise/<name>.json                (id = "minecraft:<name>")
 *   noise_settings/<name>.json       (id = "minecraft:<name>")
 */
public final class WorldgenData {

    private final String basePath; // e.g. "worldgen/1.21.10"
    private Map<String, Float> biomeTemperatures; // lazy-loaded
    /** 만들어질 때의 데이터 팩 자료 — 이름을 찾을 때 내장 자료보다 먼저 본다(팩이 없으면 비어 있다). */
    private final WorldgenPacks packs;
    /** 차원 정의가 바로 적은(이름 없는) 노이즈 설정({@link #inlineNoiseSettings}). */
    private final Map<String, JsonObject> inline = new HashMap<>();

    private WorldgenData(String basePath, WorldgenPacks packs) {
        this.basePath = basePath;
        this.packs = packs;
    }

    /**
     * 지정된 basePath 를 사용하는 WorldgenData 인스턴스를 반환한다.
     * 실제 로드는 각 메서드 호출 시 lazy 하게 수행된다.
     */
    public static WorldgenData load(String basePath) {
        return new WorldgenData(basePath, WorldgenPacks.current());
    }

    /** 서버 자원에 들어 있는 바닐라 노이즈 설정인가. */
    static boolean bundledNoiseSettings(ResourceId id) {
        return org.domi.furnace.server.data.BuiltinResources.url("worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + "/noise_settings/" + id.path() + ".json") != null;
    }

    /** 이 자료가 겹쳐 보는 데이터 팩. */
    public WorldgenPacks packs() { return packs; }

    /**
     * 이름 하나의 정의: 데이터 팩 것이 먼저, 팩이 숨긴 바닐라 것이나 없는 이름이면 null(바닐라 레지스트리가 팩을 겹치는 규칙).
     * 이름공간이 없으면 minecraft 다. 내장 자료는 minecraft 이름뿐이다.
     */
    private JsonElement find(WorldgenPacks.Kind kind, String builtinDir, String id) {
        ResourceId rid = ResourceId.parse(id);
        if (packs.active()) {
            WorldgenPacks.Item it = packs.item(kind, rid);
            if (it != null) return it.json();
            if (packs.hidesBuiltin(kind, rid)) return null;
        }
        if (!rid.namespace().equals("minecraft")) return null;
        JsonElement el = loadResource(basePath + "/" + builtinDir + "/" + rid.path() + ".json");
        return el == null && kind == WorldgenPacks.Kind.NOISE_SETTINGS ? packs.vanillaNoiseSettings(rid) : el;
    }

    private JsonElement require(WorldgenPacks.Kind kind, String builtinDir, String id, String what) {
        JsonElement el = find(kind, builtinDir, id);
        if (el == null) throw new IllegalArgumentException(what + " not found: " + id);
        return el;
    }

    /** 차원 정의에 바로 적힌 노이즈 설정을 이 자료에 이름을 붙여 둔다({@link #noiseSettings} 로 읽는다). */
    public void inlineNoiseSettings(String id, JsonObject json) { inline.put(id, json); }

    // ------------------------------------------------------------------
    // Public accessors
    // ------------------------------------------------------------------

    /**
     * 밀도 함수 JSON 을 반환한다.
     * id 형식: "minecraft:overworld/base_3d_noise" → 파일 경로:
     *   basePath/density_function/overworld/base_3d_noise.json
     *
     * 최상위 id (namespace 없는 경우) 도 허용:
     *   "minecraft:shift_x" → density_function/shift_x.json
     */
    public JsonObject densityFunction(String id) { return densityFunctionElement(id).getAsJsonObject(); }

    /** {@link #densityFunction} 과 같고, 숫자 하나나 다른 이름만 적은 정의도 돌려준다(데이터 팩). */
    public JsonElement densityFunctionElement(String id) {
        return require(WorldgenPacks.Kind.DENSITY_FUNCTION, "density_function", id, "Density function");
    }

    /**
     * 노이즈 파라미터 JSON 을 반환한다.
     * id 형식: "minecraft:continentalness" → basePath/noise/continentalness.json
     */
    public JsonElement noiseParams(String id) {
        return require(WorldgenPacks.Kind.NOISE, "noise", id, "Noise params");
    }

    /**
     * biome_parameters.json 배열을 반환한다.
     * 파일 경로: basePath/biome_parameters.json
     */
    /** basePath 아래 JSON 배열 리소스(예: biome_parameters_nether.json). */
    public JsonArray resourceArray(String name) {
        JsonElement el = loadResource(basePath + "/" + name);
        if (el == null) throw new IllegalStateException(name + " not found under " + basePath);
        return el.getAsJsonArray();
    }

    public JsonArray biomeParameters() {
        // 데이터 팩이 minecraft:overworld 목록을 다른 프리셋으로 이었으면 따라간다
        String file = parameterListFile("minecraft:overworld");
        return resourceArray(file != null ? file : "biome_parameters.json");
    }

    /** 바이옴 파라미터 목록 id(팩이 덮었으면 그 프리셋) → 내장 파일 이름. 모르는 프리셋이면 null. */
    String parameterListFile(String id) {
        WorldgenPacks.Item it = packs.item(WorldgenPacks.Kind.PARAMETER_LIST, ResourceId.parse(id));
        String preset = id;
        if (it != null) {
            preset = it.json().getAsJsonObject().get("preset").getAsString();
            if (preset.indexOf(':') < 0) preset = "minecraft:" + preset;
        }
        return switch (preset) {
            case "minecraft:overworld" -> "biome_parameters.json";
            case "minecraft:nether" -> "biome_parameters_nether.json";
            default -> null;
        };
    }

    /**
     * noise_settings JSON 을 반환한다.
     * id 형식: "minecraft:overworld" → basePath/noise_settings/overworld.json
     */
    public JsonObject noiseSettings(String id) {
        JsonObject named = inline.get(id);
        return named != null ? named : require(WorldgenPacks.Kind.NOISE_SETTINGS, "noise_settings", id, "Noise settings").getAsJsonObject();
    }

    /** 있는 노이즈 설정인가. */
    public boolean hasNoiseSettings(String id) {
        return inline.containsKey(id) || find(WorldgenPacks.Kind.NOISE_SETTINGS, "noise_settings", id) != null;
    }

    public JsonObject biome(String id) {
        return require(WorldgenPacks.Kind.BIOME, "worldgen/biome", id, "Worldgen resource").getAsJsonObject();
    }

    /** 정의(JSON)가 있는 바이옴인가 — 플러그인이 레지스트리에만 등록한 바이옴은 없다. */
    public boolean hasBiome(String id) { return find(WorldgenPacks.Kind.BIOME, "worldgen/biome", id) != null; }

    /** 설정된 카버 정의. */
    public JsonObject configuredCarver(String id) {
        return require(WorldgenPacks.Kind.CONFIGURED_CARVER, "configured_carver", id, "Configured carver").getAsJsonObject();
    }

    public JsonObject placedFeature(String id) {
        return require(WorldgenPacks.Kind.PLACED_FEATURE, "worldgen/placed_feature", id, "Worldgen resource").getAsJsonObject();
    }

    public JsonObject configuredFeature(String id) {
        return require(WorldgenPacks.Kind.CONFIGURED_FEATURE, "worldgen/configured_feature", id, "Worldgen resource").getAsJsonObject();
    }

    public boolean hasConfiguredFeature(String id) {
        return find(WorldgenPacks.Kind.CONFIGURED_FEATURE, "worldgen/configured_feature", id) != null;
    }

    public JsonObject structureSet(String id) {
        String localPath = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return jsonResource(basePath + "/structure_set_" + localPath + ".json").getAsJsonObject();
    }

    public JsonElement jsonResource(String resourcePath) {
        JsonElement el = loadResource(resourcePath);
        if (el == null) throw new IllegalArgumentException("Worldgen resource not found: " + resourcePath);
        return el;
    }

    /**
     * 바이옴의 온도값을 반환한다. 기본값 0.5f.
     * 파일 경로: basePath/biome_temperatures.json
     */
    public float biomeTemperature(String biomeName) {
        WorldgenPacks.Item it = packBiome(biomeName);
        if (it != null) return it.json().getAsJsonObject().get("temperature").getAsFloat();
        if (biomeTemperatures == null) {
            biomeTemperatures = loadBiomeTemperatures();
        }
        return biomeTemperatures.getOrDefault(biomeName, 0.5f);
    }

    /** biome의 temperature_modifier == "frozen" 여부(frozen_ocean, deep_frozen_ocean). */
    /** 바이옴 JSON 의 has_precipitation 이 거짓이 아니면 참(1.21.9 의 Biome.shouldSnow 는 강수가 없는 바이옴에 눈을 놓지 않는다). */
    public boolean biomeHasPrecipitation(String biomeName) {
        JsonElement el = find(WorldgenPacks.Kind.BIOME, "worldgen/biome", biomeName);
        if (el == null) return true;
        JsonObject b = el.getAsJsonObject();
        return !b.has("has_precipitation") || b.get("has_precipitation").getAsBoolean();
    }

    public boolean biomeFrozenModifier(String biomeName) {
        return frozenModifierCache.computeIfAbsent(biomeName, n -> {
            // 플러그인 바이옴처럼 바닐라 JSON 이 없는 이름은 보정 없음(월드젠이 레지스트리 전체 이름을 훑는 곳이 있다)
            JsonElement el = find(WorldgenPacks.Kind.BIOME, "worldgen/biome", n);
            if (el == null) return false;
            JsonObject b = el.getAsJsonObject();
            return b.has("temperature_modifier") && "frozen".equals(b.get("temperature_modifier").getAsString());
        });
    }

    private final java.util.concurrent.ConcurrentHashMap<String, Boolean> frozenModifierCache = new java.util.concurrent.ConcurrentHashMap<>();

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    /** 팩이 정의한(또는 덮은) 바이옴, 아니면 null. */
    private WorldgenPacks.Item packBiome(String name) {
        return packs.touches(WorldgenPacks.Kind.BIOME) ? packs.item(WorldgenPacks.Kind.BIOME, ResourceId.parse(name)) : null;
    }

    private Map<String, Float> loadBiomeTemperatures() {
        JsonElement el = loadResource(basePath + "/biome_temperatures.json");
        if (el == null) {
            throw new IllegalStateException("biome_temperatures.json not found: " + basePath + "/biome_temperatures.json");
        }
        Map<String, Float> map = new HashMap<>();
        for (var entry : el.getAsJsonObject().entrySet()) {
            map.put(entry.getKey(), entry.getValue().getAsFloat());
        }
        return map;
    }

    private JsonElement loadResource(String resourcePath) {
        InputStream is = org.domi.furnace.server.data.BuiltinResources.stream(resourcePath);
        if (is == null) return null;
        try (Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse resource: " + resourcePath, e);
        }
    }
}
