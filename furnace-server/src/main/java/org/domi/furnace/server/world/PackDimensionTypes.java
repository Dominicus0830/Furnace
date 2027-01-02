// 데이터 팩이 정의한 차원 타입(dimension_type) — 내장 셋을 덮거나 새로 더한 것을 서버 값과 클라이언트로 보내는 레지스트리에 싣는다.
//  - 바닐라처럼 서버 시작 때 정해져 끝까지 그대로다(WorldgenPacks 가 정의를 한 번만 읽는다).
//  - 기본 월드(오버월드·네더·엔드)가 어느 타입을 쓰는지는 팩의 dimension/<차원>.json 의 type 이 정하고, 없으면 자기 이름의 타입이다.
package org.domi.furnace.server.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.domi.furnace.api.worldgen.DimensionTypeDefinition;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.plugin.GameRegistryCodec;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.WorldgenPacks;

public final class PackDimensionTypes {

    private static final String REGISTRY = "minecraft:dimension_type";

    private PackDimensionTypes() {}

    /** 차원 타입으로 쓸 수 있는가 — 못 쓰면 이유, 쓸 수 있으면 null. */
    public static String problem(JsonElement e) {
        try {
            parse(e);
            return null;
        } catch (RuntimeException ex) {
            return ex.getMessage();
        }
    }

    /** 바닐라 DimensionType.DIRECT_CODEC. 범위 검사는 DimensionTypeDefinition 이 한다. */
    static DimensionTypeDefinition parse(JsonElement e) {
        if (!e.isJsonObject()) throw new IllegalArgumentException("not a JSON object");
        JsonObject o = e.getAsJsonObject();
        String infiniburn = req(o, "infiniburn").getAsString();
        if (!infiniburn.startsWith("#")) throw new IllegalArgumentException("Not a tag id: " + infiniburn);
        int[] light = monsterLight(req(o, "monster_spawn_light_level"));
        return new DimensionTypeDefinition(o.has("fixed_time") ? OptionalLong.of(o.get("fixed_time").getAsLong()) : OptionalLong.empty(),
                bool(o, "has_skylight"), bool(o, "has_ceiling"), bool(o, "ultrawarm"), bool(o, "natural"), req(o, "coordinate_scale").getAsDouble(),
                bool(o, "bed_works"), bool(o, "respawn_anchor_works"), integer(o, "min_y"), integer(o, "height"), integer(o, "logical_height"),
                ResourceId.parse(infiniburn.substring(1)).toString(),
                o.has("effects") ? ResourceId.parse(o.get("effects").getAsString()).toString() : DimensionTypeDefinition.EFFECTS_OVERWORLD,
                req(o, "ambient_light").getAsFloat(), bool(o, "piglin_safe"), bool(o, "has_raids"), light[0], light[1],
                integer(o, "monster_spawn_block_light_limit"),
                o.has("cloud_height") ? OptionalInt.of(o.get("cloud_height").getAsInt()) : OptionalInt.empty());
    }

    /** IntProvider 가운데 고정값과 고른 분포(바닐라 차원 타입이 쓰는 둘). */
    private static int[] monsterLight(JsonElement e) {
        if (e.isJsonPrimitive()) return new int[] {e.getAsInt(), e.getAsInt()};
        JsonObject o = e.getAsJsonObject();
        String type = o.has("type") ? ResourceId.parse(o.get("type").getAsString()).toString() : "";
        return switch (type) {
            case "minecraft:constant" -> new int[] {integer(o, "value"), integer(o, "value")};
            case "minecraft:uniform" -> new int[] {integer(o, "min_inclusive"), integer(o, "max_inclusive")};
            default -> throw new IllegalArgumentException("unsupported monster_spawn_light_level type " + type);
        };
    }

    private static JsonElement req(JsonObject o, String key) {
        if (!o.has(key)) throw new IllegalArgumentException("No key " + key);
        return o.get(key);
    }

    private static int integer(JsonObject o, String key) { return req(o, key).getAsInt(); }

    private static boolean bool(JsonObject o, String key) {
        if (req(o, key) instanceof JsonPrimitive p && p.isBoolean()) return p.getAsBoolean();
        throw new IllegalArgumentException("Not a boolean: " + key);
    }

    /** 지금 팩이 정의한 그 타입(없으면 null). */
    public static DimensionTypeDefinition definition(String typeKey) { return definition(WorldgenPacks.current(), typeKey); }

    private static DimensionTypeDefinition definition(WorldgenPacks packs, String typeKey) {
        WorldgenPacks.Item it = packs.touches(WorldgenPacks.Kind.DIMENSION_TYPE) ? packs.item(WorldgenPacks.Kind.DIMENSION_TYPE, ResourceId.parse(typeKey)) : null;
        return it == null ? null : parse(it.json());
    }

    /** 이름으로 찾은 타입(팩, 내장 차례). 모르는 이름이면 IllegalArgumentException. */
    static DimensionType named(WorldgenPacks packs, String key) {
        DimensionTypeDefinition d = definition(packs, key);
        DimensionType t = d != null ? DimensionType.fromDefinition(key, key, d, NoiseWorldSource.Dimension.OVERWORLD) : DimensionType.builtin(key);
        if (t == null) throw new IllegalArgumentException("unknown dimension type " + key);
        return t;
    }

    /** 기본 월드 vanilla 가 이 팩들에서 쓰는 타입(바뀐 것이 없으면 받은 것 그대로). */
    static DimensionType level(WorldgenPacks packs, DimensionType vanilla) {
        DimensionType type = null;
        WorldgenPacks.Item stem = packs.item(WorldgenPacks.Kind.DIMENSION, ResourceId.parse(vanilla.levelKey()));
        if (stem != null) {
            try {
                type = named(packs, ResourceId.parse(req(stem.json().getAsJsonObject(), "type").getAsString()).toString());   // 바로 적은 타입은 바닐라도 접속 때 실패한다
            } catch (RuntimeException e) {
                packs.reject(stem, WorldgenPacks.Kind.DIMENSION, "type: " + e.getMessage());
            }
        }
        if (type == null) type = named(packs, vanilla.typeKey());
        return type == vanilla ? vanilla : type.forLevel(vanilla.levelKey(), vanilla.gen());
    }

    /** 팩의 차원 타입을 넣은 레지스트리: 새 이름은 끝에 붙이고, 덮은 것은 자리를 두고 값만 싣는다. 플러그인이 등록한 것은 그대로 둔다. */
    public static RegistrySet register(RegistrySet set, WorldgenPacks packs) {
        var items = packs.items(WorldgenPacks.Kind.DIMENSION_TYPE);
        if (items.isEmpty()) return set;
        List<String> entries = new ArrayList<>(set.entries(REGISTRY));
        Map<String, NbtCompound> data = new HashMap<>();
        for (String e : entries) if (set.data(REGISTRY, e) instanceof NbtCompound d) data.put(e, d);
        for (WorldgenPacks.Item it : items.values()) {
            String id = it.id().toString();
            if (data.containsKey(id)) continue;
            if (!entries.contains(id)) entries.add(id);
            data.put(id, GameRegistryCodec.dimensionType(parse(it.json())));
        }
        return set.with(REGISTRY, entries, data);
    }
}
