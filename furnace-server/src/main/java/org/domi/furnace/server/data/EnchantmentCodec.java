// 마법부여 정의(API) ↔ 데이터 팩 JSON(효과는 다루지 않는다). 플러그인 훅(GAME_REGISTRIES)과 형식 어댑터의 레지스트리 고치기가 함께 쓴다.
package org.domi.furnace.server.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.registry.EnchantmentDefinition;

public final class EnchantmentCodec {

    private EnchantmentCodec() {}

    /** 바닐라 HolderSet 꼴: 태그 하나면 "#tag" 문자열, 아니면 id 목록. */
    static JsonElement holderSet(List<String> set) {
        if (set.size() == 1 && set.get(0).startsWith("#")) return new com.google.gson.JsonPrimitive("#" + id(set.get(0).substring(1)));
        JsonArray a = new JsonArray();
        for (String s : set) a.add(id(s));
        return a;
    }

    private static String id(String s) {
        ResourceId id = ResourceId.tryParse(s);
        if (id == null) throw new IllegalArgumentException("invalid id: " + s);
        return id.toString();
    }

    public static JsonObject json(EnchantmentDefinition e) {
        JsonObject o = new JsonObject();
        o.addProperty("anvil_cost", e.anvilCost());
        o.add("description", JsonParser.parseString(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().serialize(e.description())));
        if (!e.exclusiveSet().isEmpty()) o.add("exclusive_set", holderSet(e.exclusiveSet()));
        o.add("max_cost", cost(e.maxCost()));
        o.addProperty("max_level", e.maxLevel());
        o.add("min_cost", cost(e.minCost()));
        if (e.primaryItems() != null) o.add("primary_items", holderSet(e.primaryItems()));
        JsonArray slots = new JsonArray();
        e.slots().forEach(slots::add);
        o.add("slots", slots);
        o.add("supported_items", holderSet(e.supportedItems()));
        o.addProperty("weight", e.weight());
        return o;
    }

    /** {@link #json} 의 반대: 효과는 버린다. 묶음은 적힌 꼴 그대로(태그면 "#…" 하나). */
    public static EnchantmentDefinition definition(JsonObject o) {
        var description = org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(o.get("description").toString());
        List<String> slots = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("slots")) slots.add(e.getAsString());
        return new EnchantmentDefinition(description, set(o.get("supported_items")),
                o.has("primary_items") ? set(o.get("primary_items")) : null,
                o.has("exclusive_set") ? set(o.get("exclusive_set")) : List.of(),
                o.get("weight").getAsInt(), o.get("max_level").getAsInt(), cost(o.getAsJsonObject("min_cost")), cost(o.getAsJsonObject("max_cost")),
                o.get("anvil_cost").getAsInt(), slots);
    }

    private static List<String> set(JsonElement e) {
        if (e.isJsonPrimitive()) return List.of(e.getAsString());
        List<String> out = new ArrayList<>();
        for (JsonElement x : e.getAsJsonArray()) out.add(x.getAsString());
        return out;
    }

    private static EnchantmentDefinition.Cost cost(JsonObject o) {
        return new EnchantmentDefinition.Cost(o.get("base").getAsInt(), o.get("per_level_above_first").getAsInt());
    }

    private static JsonObject cost(EnchantmentDefinition.Cost c) {
        JsonObject o = new JsonObject();
        o.addProperty("base", c.base());
        o.addProperty("per_level_above_first", c.perLevelAboveFirst());
        return o;
    }
}
