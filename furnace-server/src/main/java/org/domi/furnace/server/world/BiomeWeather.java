// 바이옴 날씨 성질(Biome.ClimateSettings): 기본 온도·frozen 보정·강수 유무 — 바닐라 바이옴 JSON 에서. 강수 판정(Biome.getPrecipitationAt·
// shouldFreeze·shouldSnow 의 온도 부분)을 한곳에 둔다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.world.gen.BiomeClimate;
import org.domi.furnace.server.world.gen.WorldgenData;

public final class BiomeWeather {

    /** 강수 종류(Biome.Precipitation). */
    public static final String NONE = "none", RAIN = "rain", SNOW = "snow";

    public record Climate(float temperature, boolean frozen, boolean hasPrecipitation, float downfall) {

        public Climate(float temperature, boolean frozen, boolean hasPrecipitation) { this(temperature, frozen, hasPrecipitation, 0.4F); }

        /** Biome.getTemperature(pos, seaLevel): 높이 보정 온도(frozen 잡음 포함). */
        public float temperatureAt(int x, int y, int z, int seaLevel) { return BiomeClimate.temperature(temperature, frozen, x, y, z, seaLevel); }

        /** Biome.warmEnoughToRain(pos, seaLevel): 높이 보정 온도 ≥ 0.15. */
        public boolean warmEnoughToRain(int x, int y, int z, int seaLevel) { return !BiomeClimate.coldEnoughToSnow(temperature, frozen, x, y, z, seaLevel); }

        /** Biome.getPrecipitationAt(pos). */
        public String precipitationAt(int x, int y, int z, int seaLevel) {
            if (!hasPrecipitation) return NONE;
            return warmEnoughToRain(x, y, z, seaLevel) ? RAIN : SNOW;
        }
    }

    private static final Climate DEFAULT = new Climate(0.5F, false, true, 0.5F);
    private static final Map<String, Climate> CACHE = new ConcurrentHashMap<>();
    /** 플러그인 바이옴(GameRegistryStore)의 날씨 성질 — 바닐라 JSON 보다 먼저 본다. 플러그인이 꺼지면 빠진다. */
    private static final Map<String, Climate> CUSTOM = new ConcurrentHashMap<>();
    private static volatile WorldgenData data;

    private BiomeWeather() {}

    /** 바이옴 이름(minecraft:…)의 날씨 성질. 모르면 평원 같은 기본값. */
    public static Climate of(String biome) {
        if (biome == null) return DEFAULT;
        Climate c = CUSTOM.get(biome);
        if (c != null) return c;
        return CACHE.computeIfAbsent(biome, BiomeWeather::load);
    }

    /** 플러그인 바이옴의 날씨 성질을 정한다(다시 부르면 갈아 끼운다). */
    public static void putCustom(String biome, Climate climate) { CUSTOM.put(biome, climate); }

    public static void removeCustom(String biome) { CUSTOM.remove(biome); }

    /** 바이옴 정의(데이터 팩)가 바뀌었다 — 읽어 둔 것을 버린다. */
    public static void reload() {
        data = null;
        CACHE.clear();
    }

    private static Climate load(String biome) {
        try {
            WorldgenData d = data;
            if (d == null) data = d = WorldgenData.load("worldgen/" + GameVersion.RESOURCE_TAG);
            JsonObject b = d.biome(biome);
            float t = b.has("temperature") ? b.get("temperature").getAsFloat() : 0.5F;
            boolean frozen = b.has("temperature_modifier") && "frozen".equals(b.get("temperature_modifier").getAsString());
            boolean precip = !b.has("has_precipitation") || b.get("has_precipitation").getAsBoolean();
            float downfall = b.has("downfall") ? b.get("downfall").getAsFloat() : 0.5F;
            return new Climate(t, frozen, precip, downfall);
        } catch (RuntimeException e) {
            return DEFAULT;
        }
    }
}
