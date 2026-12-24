// SPDX-License-Identifier: GPL-3.0-only
// 변환기가 쓰는 net.minecraft.util.GsonHelper 조각.
package org.domi.furnace.datafix.shim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.internal.Streams;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Map;
import java.util.TreeMap;

public final class GsonHelper {
    private GsonHelper() {}

    public static JsonObject parse(String json, boolean lenient) {
        JsonReader reader = new JsonReader(new StringReader(json));
        reader.setLenient(lenient);
        return JsonParser.parseReader(reader).getAsJsonObject();
    }

    /** 키를 이름순으로, 빈칸 없이 쓴다. */
    public static String toStableString(JsonElement element) {
        StringWriter out = new StringWriter();
        try {
            Streams.write(sorted(element), new JsonWriter(out));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return out.toString();
    }

    private static JsonElement sorted(JsonElement e) {
        if (e instanceof JsonObject o) {
            Map<String, JsonElement> byKey = new TreeMap<>();
            for (var entry : o.entrySet()) byKey.put(entry.getKey(), entry.getValue());
            JsonObject out = new JsonObject();
            byKey.forEach((k, v) -> out.add(k, sorted(v)));
            return out;
        }
        if (e instanceof JsonArray a) {
            JsonArray out = new JsonArray();
            for (JsonElement v : a) out.add(sorted(v));
            return out;
        }
        return e;
    }
}
