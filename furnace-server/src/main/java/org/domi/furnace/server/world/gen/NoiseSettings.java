// 오버월드 노이즈 생성 설정값을 보관하는 불변 레코드 (noise_settings JSON 파싱 포함)
package org.domi.furnace.server.world.gen;

import com.google.gson.JsonObject;

/**
 * noise_settings JSON 의 핵심 파라미터를 담는 불변 레코드.
 *
 * cellWidth  = 4 * size_horizontal
 * cellHeight = 4 * size_vertical
 * lavaFloorY = -54 (오버월드 글로벌 상수; aquifer lava floor)
 *
 * minY·height 는 실제로 노이즈를 채우는 범위다(차원 높이로 잘렸을 수 있다). 자르기 전 값은 ownMinY·ownHeight(바닐라 ChunkGenerator.getMinY·
 * getGenDepth), genDepth 는 높이 기준점을 풀 때 쓰는 깊이(WorldGenerationContext.getGenDepth — 둘 중 작은 높이라 잘린 범위보다 클 수 있다).
 *
 * defaultBlock / defaultFluid 는 바닐라 Name 문자열 그대로 저장.
 * 블록 상태 ID 해석은 Task 13 의 BlockRegistry 에서 수행.
 */
@org.domi.furnace.server.VanillaPort({"net.minecraft.world.level.levelgen.NoiseSettings", "net.minecraft.world.level.levelgen.NoiseGeneratorSettings"})
public record NoiseSettings(
        int minY,
        int height,
        int cellWidth,
        int cellHeight,
        int seaLevel,
        String defaultBlock,
        String defaultFluid,
        int lavaFloorY,
        boolean aquifersEnabled,
        String name,
        boolean legacyRandomSource,
        boolean oreVeinsEnabled,
        int ownMinY,
        int ownHeight,
        int genDepth
) {

    /**
     * 차원 높이(levelMinY 부터 levelHeight 칸) 안으로 자른 설정(바닐라 NoiseSettings.clampToHeightAccessor). 이미 안이면 자기 자신.
     * 겹치는 높이가 없으면 IllegalArgumentException.
     */
    public NoiseSettings clampTo(int levelMinY, int levelHeight) {
        int lo = Math.max(minY, levelMinY), hi = Math.min(minY + height, levelMinY + levelHeight);
        if (lo == minY && hi == minY + height) return this;
        if (hi <= lo) throw new IllegalArgumentException("noise settings " + name + " do not reach the dimension height");
        return new NoiseSettings(lo, hi - lo, cellWidth, cellHeight, seaLevel, defaultBlock, defaultFluid, lavaFloorY, aquifersEnabled, name,
                legacyRandomSource, oreVeinsEnabled, ownMinY, ownHeight, Math.min(levelHeight, ownHeight));
    }

    /** 노이즈 설정 JSON 의 기본 블록(default_block·default_fluid) 상태 번호 — 속성을 적었으면 그 상태. */
    public static int state(org.domi.furnace.server.world.BlockRegistry reg, JsonObject noiseSettingsJson, String key) {
        return state(reg, noiseSettingsJson.getAsJsonObject(key));
    }

    /** 바닐라 BlockState.CODEC({"Name", "Properties"}) → 상태 번호. 모르는 블록이면 IllegalArgumentException. */
    public static int state(org.domi.furnace.server.world.BlockRegistry reg, JsonObject state) {
        String name = state.get("Name").getAsString();
        if (reg.stateIdsForBlock(name).isEmpty()) throw new IllegalArgumentException("unknown block " + name);
        if (!(state.get("Properties") instanceof JsonObject props) || props.isEmpty()) return reg.defaultStateId(name);
        java.util.TreeMap<String, String> map = new java.util.TreeMap<>();
        for (var e : props.entrySet()) map.put(e.getKey(), e.getValue().getAsString());
        return reg.stateIdOrAir(name, map);
    }

    /** 오버월드 lava floor Y 상수 */
    public static final int LAVA_FLOOR_Y = -54;

    /**
     * noise_settings JSON 객체에서 NoiseSettings 를 파싱한다.
     * noiseSettingsJson: data.noiseSettings("minecraft:overworld") 의 반환값.
     */
    public static NoiseSettings fromJson(JsonObject noiseSettingsJson) {
        return fromJson("minecraft:overworld", noiseSettingsJson);
    }

    /** name: noise_settings id(라우터 JSON 위치). legacy_random_source/ore_veins_enabled 도 읽는다. */
    public static NoiseSettings fromJson(String name, JsonObject noiseSettingsJson) {
        JsonObject noise = noiseSettingsJson.get("noise").getAsJsonObject();
        int minY           = noise.get("min_y").getAsInt();
        int height         = noise.get("height").getAsInt();
        int cellWidth      = 4 * noise.get("size_horizontal").getAsInt();
        int cellHeight     = 4 * noise.get("size_vertical").getAsInt();
        int seaLevel       = noiseSettingsJson.get("sea_level").getAsInt();

        String defaultBlock = noiseSettingsJson
                .get("default_block").getAsJsonObject()
                .get("Name").getAsString();
        String defaultFluid = noiseSettingsJson
                .get("default_fluid").getAsJsonObject()
                .get("Name").getAsString();

        boolean aquifersEnabled = noiseSettingsJson.get("aquifers_enabled").getAsBoolean();

        // 바닐라 globalFluidPicker: y < min(-54, seaLevel) 이면 용암, 아니면 기본 유체(seaLevel 아래).
        int lavaFloor = Math.min(LAVA_FLOOR_Y, seaLevel);
        boolean legacy = noiseSettingsJson.has("legacy_random_source") && noiseSettingsJson.get("legacy_random_source").getAsBoolean();
        boolean oreVeins = noiseSettingsJson.has("ore_veins_enabled") && noiseSettingsJson.get("ore_veins_enabled").getAsBoolean();
        return new NoiseSettings(minY, height, cellWidth, cellHeight, seaLevel,
                defaultBlock, defaultFluid, lavaFloor, aquifersEnabled, name, legacy, oreVeins, minY, height, height);
    }
}
