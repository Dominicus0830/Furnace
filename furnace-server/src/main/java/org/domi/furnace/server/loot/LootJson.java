// 전리품 JSON 공용 도우미.
package org.domi.furnace.server.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.domi.furnace.server.data.ResourceId;

final class LootJson {
    private LootJson() {}

    static JsonElement req(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null) throw new LootParseException("No key " + key + " in " + o);
        return e;
    }

    /** 네임스페이스를 붙인 id 문자열. */
    static String id(JsonObject o, String key) { return ResourceId.parse(req(o, key).getAsString()).toString(); }

    static String id(String s) { return ResourceId.parse(s).toString(); }

    /** 있어야 하는 배열(바닐라 1.20.1 getAsObject 로 읽는 children·entries). */
    static <T> List<T> reqList(JsonObject o, String key, Function<JsonElement, T> f) {
        req(o, key);
        return list(o, key, f);
    }

    static <T> List<T> list(JsonObject o, String key, Function<JsonElement, T> f) {
        JsonElement e = o.get(key);
        if (e == null) return List.of();
        // 바닐라 1.20.1 GsonHelper.getAsObject(…, X[].class): 배열만 받는다(하나짜리 객체를 목록으로 봐주지 않는다)
        if (!e.isJsonArray()) throw new LootParseException("Expected " + key + " to be a JsonArray");
        List<T> out = new ArrayList<>();
        for (JsonElement x : (JsonArray) e) out.add(f.apply(x));
        return List.copyOf(out);
    }

    static boolean bool(JsonObject o, String key, boolean def) { return o.has(key) ? o.get(key).getAsBoolean() : def; }

    static int integer(JsonObject o, String key, int def) { return o.has(key) ? o.get(key).getAsInt() : def; }
}
