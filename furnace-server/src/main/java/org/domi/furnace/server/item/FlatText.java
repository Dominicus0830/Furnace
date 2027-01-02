// 저장용 텍스트 문자열(바닐라 ComponentSerialization.flatCodec): 읽기는 Gson 관대 파서 → 텍스트 코덱,
// 쓰기는 컴포넌트 JSON 을 GsonHelper.toStableString 으로 — 객체 키를 재귀적으로 정렬한 한 줄 JSON(HTML 이스케이프 없음).
package org.domi.furnace.server.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({
        "net.minecraft.network.chat.ComponentSerialization",
        "net.minecraft.util.GsonHelper"})
public final class FlatText {
    private FlatText() {}

    /** 저장 문자열 → 바닐라가 다시 쓸 정규 문자열. */
    public static String canonical(String stored) {
        if (stored.length() > MAX_REMEMBERED) return stable(parse0(stored));
        int slot = slot(stored);
        Known k = KNOWN[slot];
        if (k == null || !k.stored.equals(stored)) KNOWN[slot] = k = new Known(stored, stable(parse0(stored)));
        return k.canonical;
    }

    /** 최근에 푼 글(이름·설명은 같은 글이 되풀이된다). 글만으로 정해지는 값이라 버릴 때가 없고, 칸이 겹치면 새 것이 덮는다. */
    private record Known(String stored, String canonical) {}

    private record KnownText(String stored, Text text) {}

    private static int slot(String stored) { return (stored.hashCode() * 0x9E3779B9) >>> (32 - 10); }

    private static final int MAX_REMEMBERED = 512;
    private static final Known[] KNOWN = new Known[1 << 10];
    private static final KnownText[] TEXTS = new KnownText[1 << 10];

    /** 저장 문자열 → 텍스트. */
    public static Text parse(String stored) {
        if (stored.length() > MAX_REMEMBERED) return parse0(stored);
        int slot = slot(stored);
        KnownText k = TEXTS[slot];
        if (k == null || !k.stored.equals(stored)) TEXTS[slot] = k = new KnownText(stored, parse0(stored));
        return k.text;
    }

    private static Text parse0(String stored) {
        JsonElement e;
        try {
            e = JsonParser.parseString(stored);   // Gson 기본(관대): 따옴표 없는 낱말도 문자열
        } catch (RuntimeException ex) {
            throw new CodecException("Failed to parse text component: " + ex.getMessage());
        }
        if (e == null || e.isJsonNull()) throw new CodecException("Failed to parse text component: null");
        try {
            return JsonTextSerializer.json().deserialize(e.toString());
        } catch (RuntimeException ex) {
            throw new CodecException("Failed to parse text component: " + ex.getMessage());
        }
    }

    /** 텍스트 → 바닐라 저장 문자열. */
    public static String stable(Text t) {
        return sorted(JsonParser.parseString(t.toJson())).toString();
    }

    // ------------------------------------------------------------------ 저장 태그·컴포넌트 값 ↔ 저장 문자열(블록 엔티티의 이름 칸은 문자열로 들고 있다)

    /** 저장 태그(글 나무) → 문자열. 없거나 읽지 못하면 null(바닐라 BlockEntity.parseCustomNameSafe). */
    public static String ofTag(Object tag) {
        Text t = Codecs.textOrNull(tag);
        return t == null ? null : stable(t);
    }

    /** 문자열 → 저장 태그(글 나무). */
    public static Object toTag(String stored) { return Codecs.textNbt(parse(stored)); }

    /** 컴포넌트 정규 값 → 문자열(없으면 null). */
    public static String ofValue(Object value) { return value == null ? null : stable(Codecs.text(value)); }

    /** 문자열 → 컴포넌트 정규 값(없으면 null). */
    public static Object toValue(String stored) { return stored == null ? null : Codecs.textValue(parse(stored)); }

    private static JsonElement sorted(JsonElement e) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            List<String> keys = new ArrayList<>(o.keySet());
            Collections.sort(keys);
            JsonObject r = new JsonObject();
            for (String k : keys) r.add(k, sorted(o.get(k)));
            return r;
        }
        if (e.isJsonArray()) {
            JsonArray r = new JsonArray();
            for (JsonElement x : e.getAsJsonArray()) r.add(sorted(x));
            return r;
        }
        return e;
    }
}
