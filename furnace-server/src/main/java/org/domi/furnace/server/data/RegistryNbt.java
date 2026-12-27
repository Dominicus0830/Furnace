// 동기화 레지스트리 항목 하나의 네트워크 NBT(바닐라 RegistryData.elementCodec 이 NbtOps 로 쓰는 것). 필드는 JSON 과 같고(바이옴만 기후·효과로 줄인다),
// 숫자는 코덱이 쓰는 종류 그대로다 — 클라이언트는 종류를 가리지 않지만 다른 버전으로 바꾸는 플러그인(ViaVersion 류)은 종류까지 본다.
// 표에 없는 숫자 자리는 값이 담기는 가장 작은 종류로 둔다.
package org.domi.furnace.server.data;

import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.util.List;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

public final class RegistryNbt {
    private RegistryNbt() {}

    public static final String BIOME = "minecraft:worldgen/biome";

    /** Biome.NETWORK_CODEC 이 보내는 필드(생성·스폰 설정은 서버만 쓴다). */
    private static final List<String> BIOME_FIELDS = List.of("has_precipitation", "temperature", "temperature_modifier", "downfall", "effects");

    public static NbtCompound encode(String registry, JsonObject json) {
        JsonObject o = json;
        if (registry.equals(BIOME)) {
            o = new JsonObject();
            for (String k : BIOME_FIELDS) if (json.has(k)) o.add(k, json.get(k));
        }
        return JsonNbt.compound(o, (path, value) -> number(registry, path, value));
    }

    private static Object number(String registry, String path, BigDecimal v) {
        String key = path.substring(path.lastIndexOf('.') + 1);
        return switch (registry) {
            case "minecraft:damage_type" -> v.floatValue();               // exhaustion
            case "minecraft:trim_material" -> key.equals("item_model_index") ? v.floatValue() : null;
            case "minecraft:dimension_type" -> switch (key) {
                case "ambient_light" -> v.floatValue();
                case "coordinate_scale" -> v.doubleValue();
                case "fixed_time" -> v.longValue();
                default -> v.intValue();
            };
            case BIOME -> biome(path, key, v);
            default -> null;
        };
    }

    private static Object biome(String path, String key, BigDecimal v) {
        if (path.startsWith(".effects.particle.options.")) return null;    // 입자 종류마다 다르다
        return switch (key) {
            case "temperature", "downfall", "probability" -> v.floatValue();
            case "tick_chance", "offset" -> v.doubleValue();
            case "range" -> v.floatValue();                                // SoundEvent.fixed_range
            default -> v.intValue();
        };
    }
}
