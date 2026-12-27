package net.minecraft.util;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;

/**
 * JSON 읽기 도우미(Mojang 이름 shim, T-212). FAWE 의 옛 도식 변환기(책·표지판 글)가 부르는 {@code fromJson}·{@code fromNullableJson} 만 둔다.
 * 동작은 바닐라 1.20.1 과 같다: lenient 를 리더에 걸고 Gson 의 그 타입 어댑터로 한 값을 읽는다. 읽기 IO 오류는 {@link JsonParseException} 으로
 * 감싸고, {@code fromJson} 은 결과가 null(빈 입력·{@code null} 리터럴)이면 "JSON data was null or empty" 로 던진다.
 */
public final class GsonHelper {

    private GsonHelper() {}

    public static <T> T fromNullableJson(Gson gson, Reader reader, Class<T> type, boolean lenient) {
        return read(gson, reader, lenient, gson.getAdapter(type));
    }

    public static <T> T fromNullableJson(Gson gson, Reader reader, TypeToken<T> type, boolean lenient) {
        return read(gson, reader, lenient, gson.getAdapter(type));
    }

    public static <T> T fromNullableJson(Gson gson, String content, Class<T> type, boolean lenient) {
        return fromNullableJson(gson, new StringReader(content), type, lenient);
    }

    public static <T> T fromJson(Gson gson, Reader reader, Class<T> type, boolean lenient) {
        return notNull(fromNullableJson(gson, reader, type, lenient));
    }

    public static <T> T fromJson(Gson gson, Reader reader, TypeToken<T> type, boolean lenient) {
        return notNull(fromNullableJson(gson, reader, type, lenient));
    }

    public static <T> T fromJson(Gson gson, String content, Class<T> type, boolean lenient) {
        return fromJson(gson, new StringReader(content), type, lenient);
    }

    public static <T> T fromJson(Gson gson, Reader reader, Class<T> type) { return fromJson(gson, reader, type, false); }

    public static <T> T fromJson(Gson gson, Reader reader, TypeToken<T> type) { return fromJson(gson, reader, type, false); }

    public static <T> T fromJson(Gson gson, String content, Class<T> type) { return fromJson(gson, content, type, false); }

    @SuppressWarnings("deprecation")   // 바닐라 1.20.1 은 setLenient(boolean) 를 부른다
    private static <T> T read(Gson gson, Reader reader, boolean lenient, com.google.gson.TypeAdapter<T> adapter) {
        try {
            JsonReader r = new JsonReader(reader);
            r.setLenient(lenient);
            return adapter.read(r);
        } catch (IOException e) {
            throw new JsonParseException(e);
        }
    }

    public static com.google.gson.JsonObject convertToJsonObject(com.google.gson.JsonElement json, String name) {
        if (json.isJsonObject()) return json.getAsJsonObject();
        throw new com.google.gson.JsonSyntaxException("Expected " + name + " to be a JsonObject, was " + getType(json));
    }

    /** 오류 문구에 쓰는 값의 종류와 내용(가운데를 줄여 10자). */
    public static String getType(com.google.gson.JsonElement json) {
        String text = shorten(String.valueOf((Object) json));
        if (json == null) return "null (missing)";
        if (json.isJsonNull()) return "null (json)";
        if (json.isJsonArray()) return "an array (" + text + ")";
        if (json.isJsonObject()) return "an object (" + text + ")";
        if (json.isJsonPrimitive()) {
            var p = json.getAsJsonPrimitive();
            if (p.isNumber()) return "a number (" + text + ")";
            if (p.isBoolean()) return "a boolean (" + text + ")";
        }
        return text;
    }

    /** 10자를 넘으면 앞 네 자와 끝 세 자만 남긴다. */
    private static String shorten(String s) { return s.length() <= 10 ? s : s.substring(0, 4) + "..." + s.substring(s.length() - 3); }

    /** 키를 이름 순서로 늘어놓은 JSON 글(같은 값이면 늘 같은 글). */
    public static String toStableString(com.google.gson.JsonElement json) {
        var out = new java.io.StringWriter();
        try {
            writeValue(new com.google.gson.stream.JsonWriter(out), json, java.util.Comparator.naturalOrder());
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return out.toString();
    }

    public static void writeValue(com.google.gson.stream.JsonWriter writer, com.google.gson.JsonElement json, java.util.Comparator<String> order) throws IOException {
        if (json == null || json.isJsonNull()) {
            writer.nullValue();
        } else if (json.isJsonPrimitive()) {
            var p = json.getAsJsonPrimitive();
            if (p.isNumber()) writer.value(p.getAsNumber());
            else if (p.isBoolean()) writer.value(p.getAsBoolean());
            else writer.value(p.getAsString());
        } else if (json.isJsonArray()) {
            writer.beginArray();
            for (var e : json.getAsJsonArray()) writeValue(writer, e, order);
            writer.endArray();
        } else if (json.isJsonObject()) {
            writer.beginObject();
            java.util.Collection<java.util.Map.Entry<String, com.google.gson.JsonElement>> entries = json.getAsJsonObject().entrySet();
            if (order != null) {
                var sorted = new java.util.ArrayList<>(entries);
                sorted.sort(java.util.Map.Entry.comparingByKey(order));
                entries = sorted;
            }
            for (var e : entries) {
                writer.name(e.getKey());
                writeValue(writer, e.getValue(), order);
            }
            writer.endObject();
        } else {
            throw new IllegalArgumentException("Couldn't write " + json.getClass());
        }
    }

    private static <T> T notNull(T v) {
        if (v == null) throw new JsonParseException("JSON data was null or empty");
        return v;
    }
}
