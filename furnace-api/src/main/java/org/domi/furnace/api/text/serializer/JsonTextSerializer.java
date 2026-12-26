// 바닐라 텍스트 JSON 과 Text 사이의 변환기다.
// 읽기는 문자열, 배열(첫 원소가 본체이고 나머지는 형제), 객체의 모든 내용 종류와 스타일 필드를 받는다.
// 무엇을 받고 무엇을 거절하는지는 바닐라 1.20.1 의 Component.Serializer·Style.Serializer·HoverEvent 와 같다(자료형이 틀리면 거절, 모르는 색·동작은 무시).
// 쓰기는 Text.toJson() 그대로다(바닐라와 같은 바이트).
package org.domi.furnace.api.text.serializer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.Content;
import org.domi.furnace.api.text.HoverEvent;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextColor;
import org.domi.furnace.api.text.TextDecoration;
import org.domi.furnace.api.text.TriState;

public final class JsonTextSerializer {

    private static final JsonTextSerializer INSTANCE = new JsonTextSerializer();

    private JsonTextSerializer() {}

    public static JsonTextSerializer json() { return INSTANCE; }

    /** Text.toJson() 와 같다. */
    public String serialize(Text text) { return text.toJson(); }

    /**
     * 바닐라 텍스트 JSON 을 Text 로.
     *
     * @throws IllegalArgumentException JSON 문법 오류, 알 수 없는 내용, 자료형이 틀린 값일 때
     */
    public Text deserialize(String json) { return toText(MiniJson.parse(json)); }

    /** 명령 인자용: text 의 start 부터 lenient JSON 값 하나를 Text 로 읽는다(바닐라 ComponentArgument). 읽은 뒤 위치를 함께 돌려준다. */
    public record Parsed(Text text, int end) {}

    public Parsed deserializePrefix(String text, int start) {
        MiniJson.Prefix p = MiniJson.parsePrefix(text, start);
        return new Parsed(toText(p.value()), p.end());
    }

    /** 명령 인자용(바닐라 StyleArgument): start 부터 lenient JSON 객체 하나를 스타일로 읽는다. */
    public record StyleParsed(Style style, int end) {}

    @SuppressWarnings("unchecked")
    public StyleParsed deserializeStylePrefix(String text, int start) {
        MiniJson.Prefix p = MiniJson.parsePrefix(text, start);
        if (!(p.value() instanceof Map<?, ?> m)) throw new IllegalArgumentException("Not a JSON object: " + p.value());
        return new StyleParsed(style((Map<String, Object>) m), p.end());
    }

    /** JSON 객체 문자열을 스타일로(알 수 없는 키는 무시). */
    @SuppressWarnings("unchecked")
    public Style deserializeStyle(String json) {
        Object o = MiniJson.parse(json);
        if (!(o instanceof Map<?, ?> m)) throw new IllegalArgumentException("Not a JSON object: " + o);
        return style((Map<String, Object>) m);
    }

    // ------------------------------------------------------------------ 내용

    private static Text toText(Object o) {
        if (o instanceof String || o instanceof Number || o instanceof Boolean) return Text.text(String.valueOf(o));
        if (o instanceof List<?> list) {
            if (list.isEmpty()) return Text.empty();
            Text first = toText(list.get(0));
            if (list.size() == 1) return first;
            List<Text> kids = new ArrayList<>(first.children());
            for (int i = 1; i < list.size(); i++) kids.add(toText(list.get(i)));
            return first.children(kids);
        }
        if (!(o instanceof Map<?, ?> m)) throw unknown(o);
        Content content = content(m);
        List<Text> kids = List.of();
        if (m.containsKey("extra")) {
            List<?> extra = array(m, "extra");
            if (extra.isEmpty()) throw new IllegalArgumentException("Unexpected empty array of components");
            kids = new ArrayList<>(extra.size());
            for (Object e : extra) kids.add(toText(e));
        }
        return Text.of(content, style(m), kids);
    }

    private static IllegalArgumentException unknown(Object o) {
        return new IllegalArgumentException("Don't know how to turn " + MiniJson.write(o) + " into a Component");
    }

    private static Content content(Map<?, ?> m) {
        if (m.containsKey("text")) return new Content.Literal(string(m, "text"));
        if (m.containsKey("translate")) {
            String key = string(m, "translate"), fallback = string(m, "fallback", null);
            List<Object> args = new ArrayList<>();
            if (m.containsKey("with")) for (Object a : array(m, "with")) args.add(unwrap(a, toText(a)));
            return new Content.Translatable(key, fallback, args);
        }
        if (m.containsKey("score")) {
            Map<?, ?> score = object(m, "score");
            if (!score.containsKey("name") || !score.containsKey("objective")) {
                throw new IllegalArgumentException("A score component needs a least a name and an objective");
            }
            return new Content.Score(string(score, "name"), string(score, "objective"));
        }
        if (m.containsKey("selector")) {
            Text separator = separator(m);
            return new Content.Selector(string(m, "selector"), separator);
        }
        if (m.containsKey("keybind")) return new Content.Keybind(string(m, "keybind"));
        if (!m.containsKey("nbt")) throw unknown(m);
        String path = string(m, "nbt");
        Text separator = separator(m);
        boolean interpret = m.containsKey("interpret") && flag("interpret", m.get("interpret"));
        Content.NbtSource source;
        if (m.containsKey("block")) source = new Content.NbtSource.Block(string(m, "block"));
        else if (m.containsKey("entity")) source = new Content.NbtSource.Entity(string(m, "entity"));
        else if (m.containsKey("storage")) source = new Content.NbtSource.Storage(id(string(m, "storage")));
        else throw unknown(m);
        return new Content.Nbt(path, interpret, separator, source);
    }

    /**
     * unwrapTextArgument: 글자·숫자·참거짓 하나로 적은 인자는 글자로 둔다. 묶음으로 적은 글({@code {"text":"a"}})은 꾸밈이 없어도 글로 남는다
     * (바닐라 Style.isEmpty 는 EMPTY 와 같은 객체인지만 보고, 묶음에서 읽은 스타일은 늘 새 객체다).
     */
    private static Object unwrap(Object json, Text t) {
        while (json instanceof List<?> l && l.size() == 1) json = l.get(0);
        return json instanceof Map || json instanceof List ? t : String.valueOf(json);
    }

    private static Text separator(Map<?, ?> m) { return m.containsKey("separator") ? toText(m.get("separator")) : null; }

    // ------------------------------------------------------------------ 스타일

    private static Style style(Map<?, ?> m) {
        Style s = Style.empty();
        if (m.containsKey("color")) {
            TextColor color = TextColor.parse(string(m, "color"));
            if (color != null) s = s.color(color);
        }
        for (TextDecoration d : TextDecoration.values()) {
            if (m.containsKey(d.key())) s = s.decoration(d, TriState.of(flag(d.key(), m.get(d.key()))));
        }
        String insertion = string(m, "insertion", null);
        if (insertion != null) s = s.insertion(insertion);
        if (m.containsKey("clickEvent")) {
            Map<?, ?> click = object(m, "clickEvent");
            ClickEvent.Action action = ClickEvent.Action.byKey(string(click, "action", null));
            String value = string(click, "value", null);
            if (action != null && action != ClickEvent.Action.OPEN_FILE && value != null) s = s.clickEvent(new ClickEvent(action, value));
        }
        if (m.containsKey("hoverEvent")) {
            HoverEvent hover = hover(object(m, "hoverEvent"));
            if (hover != null) s = s.hoverEvent(hover);
        }
        if (m.containsKey("font")) s = s.font(font(string(m, "font")));
        return s;
    }

    private static String font(String name) {
        try {
            return id(name);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid font name: " + name, e);
        }
    }

    /** JsonElement.getAsBoolean: 참·거짓이 아닌 글자와 숫자는 "true" 일 때만 참이다(1 은 거짓). */
    private static boolean flag(String key, Object o) {
        if (o instanceof Boolean b) return b;
        if (o instanceof String || o instanceof Number) return Boolean.parseBoolean(o.toString());
        if (o instanceof List<?> l && l.size() == 1) return flag(key, l.get(0));
        throw wrong(key, "a Boolean", o);
    }

    // ------------------------------------------------------------------ 호버(contents / 옛 형식 value)

    private static HoverEvent hover(Map<?, ?> h) {
        String action = string(h, "action", null);
        if (action == null) return null;
        boolean modern = h.containsKey("contents");
        Object json = h.get(modern ? "contents" : "value");
        switch (action) {
            case "show_text": return absent(json) ? null : HoverEvent.showText(toText(json));
            case "show_item": return modern ? item(json) : absent(json) ? null : legacyItem(toText(json).plainText());
            case "show_entity": return modern ? entity(json) : absent(json) ? null : legacyEntity(toText(json).plainText());
            default: return null;
        }
    }

    /** 글로 읽으면 없는 것(null)이 되는 값. */
    private static boolean absent(Object json) { return json == null || json instanceof List<?> l && l.isEmpty(); }

    private static HoverEvent item(Object json) {
        if (json instanceof String || json instanceof Number || json instanceof Boolean) return new HoverEvent.ShowItem(id(json.toString()), 1, null);
        if (!(json instanceof Map<?, ?> m)) throw wrong("item", "a JsonObject", json);
        String id = id(string(m, "id"));
        int count = 1;
        if (m.containsKey("count")) {
            if (!(m.get("count") instanceof Number n)) throw wrong("count", "a Int", m.get("count"));
            count = n.intValue();
        }
        String tag = null;
        if (m.containsKey("tag")) {
            String text = string(m, "tag");
            try {
                tag = NbtCompound.parse(text).toString();
            } catch (IllegalArgumentException e) {
                // 바닐라: 읽을 수 없는 tag 는 없는 것으로 친다
            }
        }
        return new HoverEvent.ShowItem(id, count, tag);
    }

    private static HoverEvent legacyItem(String snbt) {
        try {
            NbtCompound stack = NbtCompound.parse(snbt);
            if (stack.getString("id").isEmpty() || stack.getByte("Count") <= 0) return new HoverEvent.ShowItem("minecraft:air", 0, null);
            return new HoverEvent.ShowItem(id(stack.getString("id")), stack.getByte("Count"), stack.get("tag") instanceof NbtCompound tag ? tag.toString() : null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static HoverEvent entity(Object json) {
        if (!(json instanceof Map<?, ?> m)) return null;
        String type = id(string(m, "type"));
        UUID id = UUID.fromString(string(m, "id"));
        return new HoverEvent.ShowEntity(type, id, absent(m.get("name")) ? null : toText(m.get("name")));
    }

    private static HoverEvent legacyEntity(String snbt) {
        try {
            NbtCompound entity = NbtCompound.parse(snbt);
            Object name = entity.getString("name").isBlank() ? null : MiniJson.parse(entity.getString("name"));
            return new HoverEvent.ShowEntity(id(entity.getString("type")), UUID.fromString(entity.getString("id")), absent(name) ? null : toText(name));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 자료형(바닐라 GsonHelper)

    private static String string(Map<?, ?> m, String key) {
        Object o = m.get(key);
        if (o instanceof String || o instanceof Number || o instanceof Boolean) return o.toString();
        if (!m.containsKey(key)) throw new IllegalArgumentException("Missing " + key + ", expected to find a string");
        throw wrong(key, "a string", o);
    }

    private static String string(Map<?, ?> m, String key, String absent) { return m.containsKey(key) ? string(m, key) : absent; }

    private static List<?> array(Map<?, ?> m, String key) {
        if (m.get(key) instanceof List<?> l) return l;
        throw wrong(key, "a JsonArray", m.get(key));
    }

    private static Map<?, ?> object(Map<?, ?> m, String key) {
        if (m.get(key) instanceof Map<?, ?> o) return o;
        throw wrong(key, "a JsonObject", m.get(key));
    }

    private static IllegalArgumentException wrong(String key, String expected, Object o) {
        String json = MiniJson.write(o);
        if (json.length() > 10) json = json.substring(0, 4) + "..." + json.substring(json.length() - 3);
        String kind = switch (o) {
            case null -> "null (json)";
            case List<?> l -> "an array (" + json + ")";
            case Map<?, ?> m -> "an object (" + json + ")";
            case Number n -> "a number (" + json + ")";
            case Boolean b -> "a boolean (" + json + ")";
            default -> json;
        };
        return new IllegalArgumentException("Expected " + key + " to be " + expected + ", was " + kind);
    }

    /** ResourceLocation: 이름공간이 없으면 minecraft, 쓸 수 없는 글자가 있으면 거절. */
    private static String id(String s) {
        int colon = s.indexOf(':');
        String namespace = colon < 1 ? "minecraft" : s.substring(0, colon), path = s.substring(colon + 1);
        if (!allowed(namespace, "")) throw new IllegalArgumentException("Non [a-z0-9_.-] character in namespace of location: " + namespace + ":" + path);
        if (!allowed(path, "/")) throw new IllegalArgumentException("Non [a-z0-9/._-] character in path of location: " + namespace + ":" + path);
        return namespace + ":" + path;
    }

    private static boolean allowed(String s, String more) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || more.indexOf(c) >= 0)) return false;
        }
        return true;
    }
}
