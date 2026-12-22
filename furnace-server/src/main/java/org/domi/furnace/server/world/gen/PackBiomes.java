// 데이터 팩이 정의한 바이옴(worldgen/biome) — 레지스트리 항목과 클라이언트 전송 데이터, 날씨 성질, 몹 스폰을 팩에서 온 것으로 맞춘다.
package org.domi.furnace.server.world.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.data.JsonNbt;
import org.domi.furnace.server.entity.spawn.BiomeSpawns;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BiomeWeather;

public final class PackBiomes {

    private static final String REGISTRY = "minecraft:worldgen/biome";
    /** 바닐라 Biome.NETWORK_CODEC 의 필드(생성 설정·스폰은 보내지 않는다). */
    private static final List<String> NETWORK_FIELDS = List.of("has_precipitation", "temperature", "temperature_modifier", "downfall", "effects");
    private static final List<String> REQUIRED_EFFECTS = List.of("fog_color", "water_color", "water_fog_color", "sky_color");

    private PackBiomes() {}

    /** 바이옴 정의로 쓸 수 있는가 — 못 쓰면 이유, 쓸 수 있으면 null. */
    static String problem(JsonElement e) {
        if (!e.isJsonObject()) return "not a JSON object";
        JsonObject o = e.getAsJsonObject();
        for (String k : List.of("has_precipitation", "temperature", "downfall")) if (!o.has(k)) return "No key " + k;
        if (!(o.get("effects") instanceof JsonObject effects)) return "No key effects";
        for (String k : REQUIRED_EFFECTS) if (!effects.has(k)) return "No key effects." + k;
        try {
            BiomeSpawns.installable(o);
        } catch (RuntimeException ex) {
            return "spawners: " + ex.getMessage();
        }
        return null;
    }

    /**
     * 팩 바이옴을 넣은 레지스트리. 새 이름은 끝에 붙여(바닐라 번호는 그대로) 이름·번호 짝을 지키고, 덮어쓴 바닐라 바이옴은 자리를 두고 데이터만 싣는다
     * (클라이언트는 바닐라 정의를 알고 있어 데이터를 보내지 않으면 예전 색으로 보인다). 팩에 바이옴이 없으면 받은 것 그대로.
     */
    public static RegistrySet register(RegistrySet set, WorldgenPacks packs) {
        var items = packs.items(WorldgenPacks.Kind.BIOME);
        if (items.isEmpty()) return set;
        List<String> entries = new ArrayList<>(set.entries(REGISTRY));
        Map<String, NbtCompound> data = new HashMap<>();
        for (String e : entries) if (set.data(REGISTRY, e) instanceof NbtCompound d) data.put(e, d);
        for (WorldgenPacks.Item it : items.values()) {
            String id = it.id().toString();
            if (data.containsKey(id)) continue;   // 플러그인이 등록한 바이옴
            if (!entries.contains(id)) entries.add(id);
            JsonObject full = it.json().getAsJsonObject(), network = new JsonObject();
            for (String k : NETWORK_FIELDS) if (full.has(k)) network.add(k, full.get(k));
            data.put(id, JsonNbt.compound(network));
        }
        return set.with(REGISTRY, entries, data);
    }

    /** 지금 팩에 맞춰 날씨 성질과 스폰 표를 바꾼다(팩을 걸거나 내릴 때). */
    static void install(WorldgenPacks packs) {
        BiomeWeather.reload();
        Map<String, JsonObject> biomes = new HashMap<>();
        packs.items(WorldgenPacks.Kind.BIOME).forEach((id, it) -> biomes.put(id.toString(), it.json().getAsJsonObject()));
        BiomeSpawns.installPack(biomes);
    }
}
