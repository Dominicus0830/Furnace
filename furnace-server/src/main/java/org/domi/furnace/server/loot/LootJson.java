// 전리품 JSON 공용 도우미.
package org.domi.furnace.server.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.domi.furnace.server.data.ResourceId;

public final class LootJson {
    private LootJson() {}

    // ------------------------------------------------------------------ 바닐라 GsonHelper 가 받는 만큼만 받는다(배열 한 칸짜리를 값으로 보는 gson 의 너그러움은 막는다)

    /** 바닐라 술어의 "없거나 null 이면 ANY" 자리. */
    public static boolean absent(JsonElement e) { return e == null || e.isJsonNull(); }

    /** convertToJsonObject. */
    public static JsonObject object(JsonElement e, String what) {
        if (e == null || !e.isJsonObject()) throw expected(what, "a JsonObject", e);
        return e.getAsJsonObject();
    }

    /** getAsJsonObject(o, key, 빈 객체): 없을 때만 빈 객체, null 은 오류. */
    public static JsonObject objectOrEmpty(JsonObject o, String key) { return o.has(key) ? object(o.get(key), key) : new JsonObject(); }

    /** convertToJsonArray. */
    public static JsonArray array(JsonElement e, String what) {
        if (e == null || !e.isJsonArray()) throw expected(what, "a JsonArray", e);
        return e.getAsJsonArray();
    }

    /** convertToString: 원시값이면 무엇이든 글자로. */
    public static String string(JsonElement e, String what) {
        if (e == null || !e.isJsonPrimitive()) throw expected(what, "a string", e);
        return e.getAsString();
    }

    /** getAsString(o, key): 없으면 오류. */
    public static String string(JsonObject o, String key) { return string(o.get(key), key); }

    /** convertToBoolean. */
    public static boolean bool(JsonElement e, String what) {
        if (e == null || !e.isJsonPrimitive()) throw expected(what, "a Boolean", e);
        return e.getAsBoolean();
    }

    /** 키가 있으면 참·거짓(null 은 오류), 없으면 null(조건 없음). */
    public static Boolean optionalBool(JsonObject o, String key) { return o.has(key) ? bool(o.get(key), key) : null; }

    private static LootParseException expected(String what, String type, JsonElement e) {
        return new LootParseException(e == null ? "Missing " + what + ", expected to find " + type : "Expected " + what + " to be " + type + ", was " + e);
    }

    /** new ResourceLocation(글자): 잘못된 이름은 오류. */
    public static String location(JsonElement e, String what) { return id(string(e, what)); }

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
