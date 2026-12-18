package org.domi.furnace.compat.paper;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.compat.nms.NmsChunks;

/**
 * Paper UnsafeValues#serializeItemAsJson·deserializeItemFromJson: 서버가 주는 JsonOps 모양 나무(Map·List·String·Boolean·수)와 Gson 사이를 옮긴다.
 * 수는 서버가 준 자바 형식 그대로 JsonPrimitive 에 담는다(JsonOps.createFloat 등과 같다).
 */
public final class CompatItemJson {
    private CompatItemJson() {}

    public static JsonObject serialize(ItemStack itemStack) {
        com.google.common.base.Preconditions.checkNotNull(itemStack, "Cannot serialize empty ItemStack");
        com.google.common.base.Preconditions.checkArgument(!itemStack.isEmpty(), "Cannot serialize empty ItemStack");
        JsonObject item = toGson(NmsChunks.bridge().itemToJson(CompatItems.toFurnace(itemStack))).getAsJsonObject();
        item.addProperty("DataVersion", org.bukkit.craftbukkit.util.CraftMagicNumbers.INSTANCE.getDataVersion());
        return item;
    }

    public static ItemStack deserialize(JsonObject data) {
        com.google.common.base.Preconditions.checkNotNull(data, "null cannot be deserialized");
        int dataVersion = data.get("DataVersion").getAsInt();
        @SuppressWarnings("unchecked")
        Map<String, Object> tree = (Map<String, Object>) fromGson(data);
        return CompatItems.copyOf(NmsChunks.bridge().itemFromJson(tree, dataVersion));
    }

    static JsonElement toGson(Object v) {
        if (v instanceof Map<?, ?> m) {
            JsonObject o = new JsonObject();
            for (var e : m.entrySet()) o.add((String) e.getKey(), toGson(e.getValue()));
            return o;
        }
        if (v instanceof List<?> l) {
            JsonArray a = new JsonArray(l.size());
            for (Object x : l) a.add(toGson(x));
            return a;
        }
        if (v instanceof String s) return new JsonPrimitive(s);
        if (v instanceof Boolean b) return new JsonPrimitive(b);
        if (v instanceof Number n) return new JsonPrimitive(n);
        if (v == null) return JsonNull.INSTANCE;
        throw new IllegalArgumentException("not a JSON value: " + v.getClass());
    }

    static Object fromGson(JsonElement e) {
        if (e.isJsonObject()) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (var x : e.getAsJsonObject().entrySet()) m.put(x.getKey(), fromGson(x.getValue()));
            return m;
        }
        if (e.isJsonArray()) {
            List<Object> l = new ArrayList<>(e.getAsJsonArray().size());
            for (JsonElement x : e.getAsJsonArray()) l.add(fromGson(x));
            return l;
        }
        if (e.isJsonNull()) return null;
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isBoolean()) return p.getAsBoolean();
        if (p.isNumber()) return p.getAsNumber();
        return p.getAsString();
    }
}
