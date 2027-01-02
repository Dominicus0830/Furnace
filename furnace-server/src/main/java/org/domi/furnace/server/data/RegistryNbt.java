// 동기화 레지스트리 항목 하나의 네트워크 NBT(바닐라 RegistryData.elementCodec 이 NbtOps 로 쓰는 것). 필드는 JSON 과 같고(바이옴만 기후·효과로 줄인다),
// 숫자는 코덱이 쓰는 종류 그대로다 — 클라이언트는 종류를 가리지 않지만 다른 버전으로 바꾸는 플러그인(ViaVersion 류)은 종류까지 본다.
// 종류 표는 Paper 1.21.1 이 "아는 팩 없음" 클라이언트에 보내는 바닐라 항목 전부(11개 레지스트리 313개)와 맞췄다. 그 항목들에 없는 숫자 자리
// (데이터 팩 마법부여가 쓰는 드문 술어 등)는 값이 담기는 가장 작은 종류로 둔다.
package org.domi.furnace.server.data;

import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

public final class RegistryNbt {
    private RegistryNbt() {}

    public static final String BIOME = "minecraft:worldgen/biome";

    /** Biome.NETWORK_CODEC 이 보내는 필드(생성·스폰 설정은 서버만 쓴다). */
    private static final List<String> BIOME_FIELDS = List.of("has_precipitation", "temperature", "temperature_modifier", "downfall", "effects");

    /** 마법부여 효과 안에서 정수인 자리(나머지는 float, 움직임 술어의 범위는 double). */
    private static final Set<String> EFFECT_INTS = Set.of("offset[]", "periodic_tick");

    /** 마법부여 효과가 쓰는 float 필드. */
    private static final Set<String> EFFECT_FLOATS = Set.of("value", "base", "per_level_above_first", "added", "values[]", "chance", "amount",
            "volume", "pitch", "min", "max", "min_inclusive", "max_exclusive", "height", "radius", "duration", "min_duration", "max_duration", "min_amplifier",
            "max_amplifier", "min_damage", "max_damage", "factor", "speed", "movement_scale", "offset", "knockback_multiplier");

    public static NbtCompound encode(String registry, JsonObject json) {
        JsonObject o = json;
        if (registry.equals(BIOME)) {
            o = new JsonObject();
            for (String k : BIOME_FIELDS) if (json.has(k)) o.add(k, json.get(k));
        } else if (registry.endsWith("_variant") && json.has("spawn_conditions")) {   // 동물 변종의 NETWORK_CODEC: 스폰 조건은 보내지 않는다
            o = json.deepCopy();
            o.remove("spawn_conditions");
        }
        NbtCompound out = JsonNbt.compound(o, (path, value) -> number(registry, path, value));
        if (registry.equals("minecraft:enchantment")) intStreams(out);
        return out;
    }

    /** 1.21.5+ NbtOps 는 수 목록을 배열로 바꾸지 않는다 — Vec3i(offset)만 INT_STREAM 코덱이라 int 배열이 된다. */
    private static void intStreams(Object tag) {
        if (tag instanceof NbtList l) {
            for (Object v : l.items()) intStreams(v);
        } else if (tag instanceof NbtCompound c) {
            for (var e : c.tags().entrySet()) {
                if (e.getKey().equals("offset") && e.getValue() instanceof NbtList l && l.elementType() == NbtIo.TAG_INT)
                    e.setValue(l.items().stream().mapToInt(v -> (Integer) v).toArray());
                else intStreams(e.getValue());
            }
        }
    }

    private static Object number(String registry, String path, BigDecimal v) {
        String key = path.substring(path.lastIndexOf('.') + 1);
        return switch (registry) {
            case "minecraft:damage_type" -> v.floatValue();               // exhaustion
            case "minecraft:painting_variant" -> v.intValue();
            case "minecraft:test_instance" -> v.intValue();             // max_ticks·setup_ticks 등
            case "minecraft:dialog" -> switch (key) {
                case "start", "end", "step", "initial" -> v.floatValue();   // 수 범위 입력
                default -> v.intValue();
            };
            case "minecraft:jukebox_song" -> switch (key) {
                case "length_in_seconds" -> v.floatValue();
                case "comparator_output" -> v.intValue();
                default -> null;
            };
            case "minecraft:instrument" -> key.equals("use_duration") || key.equals("range") ? v.floatValue() : null;
            case "minecraft:dimension_type" -> switch (key) {
                case "ambient_light" -> v.floatValue();
                case "coordinate_scale" -> v.doubleValue();
                case "fixed_time" -> v.longValue();
                default -> v.intValue();
            };
            case BIOME -> biome(path, key, v);
            case "minecraft:enchantment" -> enchantment(path, key, v);
            default -> null;
        };
    }

    private static Object biome(String path, String key, BigDecimal v) {
        if (path.startsWith(".effects.particle.options.")) return null;    // 입자 종류마다 다르다
        return switch (key) {
            case "temperature", "downfall", "probability", "music_volume" -> v.floatValue();
            case "tick_chance", "offset" -> v.doubleValue();
            case "range" -> v.floatValue();                                // SoundEvent.fixed_range
            default -> v.intValue();
        };
    }

    private static Object enchantment(String path, String key, BigDecimal v) {
        if (!path.startsWith(".effects.")) return path.startsWith(".description") ? null : v.intValue();
        if (EFFECT_INTS.contains(key)) return v.intValue();
        if (path.contains(".movement.")) return v.doubleValue();
        return EFFECT_FLOATS.contains(key) ? v.floatValue() : null;
    }
}
