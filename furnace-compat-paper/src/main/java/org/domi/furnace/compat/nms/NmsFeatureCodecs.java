package org.domi.furnace.compat.nms;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * 지형지물 설정의 Paper 코덱 읽기·쓰기(바이옴 장식 다리 3단계, 2026-12-20). 서버 내장 JSON 은 Paper 가 같은 코덱으로 읽는 데이터 팩 그대로라,
 * Paper 의 설정 코덱({@link Feature#configuredCodec()})으로 푼 객체가 곧 Paper 의 값이다. 반대로 서버가 이름을 모르는(바로 적었거나 플러그인이 만든)
 * 지형지물은 Paper 코덱으로 JSON 을 써서 서버에 넘긴다.
 *
 * <p>DataFixerUpper 타입을 직접 쓰므로 {@link NmsDfu#visible()} 가 참일 때만 부른다 — 라이브러리 없이 링크되는 클래스에 DFU 참조가 섞이지 않게
 * 떼어 놓았다({@code CompatLinkTest} 건너뛰기 목록).
 */
final class NmsFeatureCodecs {

    private NmsFeatureCodecs() {}

    @SuppressWarnings("unchecked")
    private static DynamicOps<JsonElement> ops() {
        try {
            DynamicOps<JsonElement> json = (DynamicOps<JsonElement>) Class.forName("com.mojang.serialization.JsonOps", true,
                    NmsFeatureCodecs.class.getClassLoader()).getField("INSTANCE").get(null);
            return RegistryOps.create(json, RegistryAccess.SERVER);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("DataFixerUpper JsonOps is not visible", e);
        }
    }

    /** 설정된 지형지물 JSON({@code {"type":…, "config":…}})의 설정을 그 종류의 Paper 코덱으로. 코덱이 없거나 풀지 못하면 IllegalArgumentException. */
    static FeatureConfiguration decodeConfig(Feature<?> feature, JsonObject configured) {
        var codec = feature.configuredCodec();
        if (codec == null) throw new IllegalArgumentException("the feature type " + feature + " has no Paper codec on this server");
        JsonObject map = new JsonObject();
        map.add("config", configured.has("config") ? configured.get("config") : new JsonObject());
        ConfiguredFeature<?, ?> cf = NmsDfuResults.orThrow(codec.codec().parse(ops(), map), IllegalArgumentException::new);
        return cf.config();
    }

    /** 처리 목록 JSON({@code {"processors": […]}}) → Paper {@code StructureProcessorList}(StructureProcessorType.DIRECT_CODEC). */
    static Object decodeProcessorList(JsonObject json) {
        return decode("net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType", "DIRECT_CODEC", json);
    }

    /** 구조물의 몹 덮어쓰기 하나({@code {"bounding_box": …, "spawns": […]}}) → Paper {@code StructureSpawnOverride}. */
    static Object decodeSpawnOverride(JsonObject json) {
        return decode("net.minecraft.world.level.levelgen.structure.StructureSpawnOverride", "CODEC", json);
    }

    /** 구조물 JSON 전체 → 종류의 진짜 클래스 객체(Paper {@code Structure.DIRECT_CODEC}). */
    static net.minecraft.world.level.levelgen.structure.Structure decodeStructure(JsonObject json) {
        return (net.minecraft.world.level.levelgen.structure.Structure) decode("net.minecraft.world.level.levelgen.structure.Structure", "DIRECT_CODEC", json);
    }

    /** 바이옴 원천 JSON(생성기 정의의 {@code biome_source}) → 종류의 진짜 클래스 객체(Paper {@code BiomeSource.CODEC}). */
    static net.minecraft.world.level.biome.BiomeSource decodeBiomeSource(JsonObject json) {
        return (net.minecraft.world.level.biome.BiomeSource) decode("net.minecraft.world.level.biome.BiomeSource", "CODEC", json);
    }

    /** 노이즈 설정 JSON → Paper {@code NoiseGeneratorSettings}(DIRECT_CODEC). */
    static net.minecraft.world.level.levelgen.NoiseGeneratorSettings decodeNoiseSettings(JsonObject json) {
        return (net.minecraft.world.level.levelgen.NoiseGeneratorSettings) decode("net.minecraft.world.level.levelgen.NoiseGeneratorSettings", "DIRECT_CODEC", json);
    }

    @SuppressWarnings("unchecked")
    private static Object decode(String owner, String field, JsonObject json) {
        Codec<Object> codec;
        try {
            codec = (Codec<Object>) Class.forName(owner, true, NmsFeatureCodecs.class.getClassLoader()).getField(field).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the Paper codec " + owner + "." + field + " is not loaded", e);
        }
        if (codec == null) throw new IllegalStateException("the Paper codec " + owner + "." + field + " is not loaded");
        return NmsDfuResults.orThrow(codec.parse(ops(), json), IllegalArgumentException::new);
    }

    /** 배치된 지형지물을 Paper 코덱(PlacedFeature.DIRECT_CODEC)으로 JSON 글로. 쓸 수 없으면(레지스트리 밖 종류 등) null. */
    static String encodePlaced(PlacedFeature placed) { return encode(PlacedFeature.class, "DIRECT_CODEC", placed); }

    /** 설정된 지형지물을 Paper 코덱(ConfiguredFeature.DIRECT_CODEC)으로 JSON 글로. 쓸 수 없으면 null. */
    static String encodeConfigured(ConfiguredFeature<?, ?> configured) { return encode(ConfiguredFeature.class, "DIRECT_CODEC", configured); }

    @SuppressWarnings("unchecked")
    private static <T> String encode(Class<?> owner, String field, T value) {
        Codec<T> codec;
        try {
            codec = (Codec<T>) owner.getField(field).get(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
        if (codec == null) return null;
        try {
            return codec.encodeStart(ops(), value).result().map(JsonElement::toString).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
