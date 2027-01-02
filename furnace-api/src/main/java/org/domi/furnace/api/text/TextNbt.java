// 플레이 단계 텍스트 NBT 인코딩이다. 바닐라 ComponentSerialization + NbtOps 와 같은 바이트를 만든다.
// 규칙은 다음과 같다.
//   스타일·자식 없는 글자는 String 태그로 접힌다.
//   CompoundTag 는 HashMap 순서를 따른다(같은 삽입 순서의 HashMap 으로 재현한다).
//   리스트는 원소 종류가 같으면 그 종류의 리스트가 된다(1.21.5 부터 수만 있어도 배열 태그가 되지 않는다).
//   종류가 섞이면 compound 가 아닌 원소를 {"": 값} 으로 감싼다(NbtOps 이종 리스트).
package org.domi.furnace.api.text;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class TextNbt {

    private static final byte END = 0, BYTE = 1, SHORT = 2, INT = 3, LONG = 4, FLOAT = 5, DOUBLE = 6, BYTE_ARRAY = 7, STRING = 8, LIST = 9,
            COMPOUND = 10, INT_ARRAY = 11, LONG_ARRAY = 12;

    private TextNbt() {}

    /** NBT 리스트 값(원소 태그 종류와 원소들). */
    private record ListTag(byte type, List<Object> items) {}

    /** {"": 값} 감싸기(NbtOps 이종 리스트). */
    private static final class Wrapper extends HashMap<String, Object> {}

    static byte[] encode(Text t) {
        Object tag = toTag(t);
        ByteArrayOutputStream bos = new ByteArrayOutputStream(64);
        try (DataOutputStream out = new DataOutputStream(bos)) {
            out.writeByte(typeOf(tag));
            writePayload(out, tag);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bos.toByteArray();
    }

    /** 스타일만의 compound(바닐라 Style.Serializer.CODEC + NbtOps). 점수판 styled 숫자 형식이 쓴다. 빈 스타일은 빈 compound 다. */
    static byte[] encodeStyle(Style s) {
        Map<String, Object> m = new HashMap<>();
        putStyle(s, m);
        ByteArrayOutputStream bos = new ByteArrayOutputStream(32);
        try (DataOutputStream out = new DataOutputStream(bos)) {
            out.writeByte(COMPOUND);
            writePayload(out, m);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bos.toByteArray();
    }

    // ------------------------------------------------------------------ Text → 태그 트리

    private static Object toTag(Text t) {
        String collapsed = t.collapseToString();
        if (collapsed != null) return collapsed;
        Map<String, Object> m = new HashMap<>();
        switch (t.content()) {
            case Content.Literal l -> m.put("text", l.text());
            case Content.Translatable tr -> {
                m.put("translate", tr.key());
                if (tr.fallback() != null) m.put("fallback", tr.fallback());
                if (!tr.args().isEmpty()) {
                    List<Object> args = new ArrayList<>(tr.args().size());
                    for (Object a : tr.args()) args.add(argTag(a));
                    m.put("with", list(args));
                }
            }
            case Content.Keybind k -> m.put("keybind", k.keybind());
            case Content.Score s -> {
                Map<String, Object> sc = new HashMap<>();
                sc.put("name", s.name());
                sc.put("objective", s.objective());
                m.put("score", sc);
            }
            case Content.Selector s -> {
                m.put("selector", s.pattern());
                if (s.separator() != null) m.put("separator", toTag(s.separator()));
            }
            case Content.Sprite sp -> {
                if (!sp.atlas().equals(Content.Sprite.DEFAULT_ATLAS)) m.put("atlas", sp.atlas());
                m.put("sprite", sp.sprite());
            }
            case Content.PlayerHead ph -> {
                m.put("player", fromNbt(TextNbt.profileFields(ph.player())));
                if (!ph.hat()) m.put("hat", (byte) 0);
            }
            case Content.Nbt n -> {
                m.put("nbt", n.path());
                if (n.interpret()) m.put("interpret", (byte) 1);
                if (n.separator() != null) m.put("separator", toTag(n.separator()));
                switch (n.source()) {
                    case Content.NbtSource.Block b -> m.put("block", b.pos());
                    case Content.NbtSource.Entity e -> m.put("entity", e.selector());
                    case Content.NbtSource.Storage st -> m.put("storage", st.id());
                }
            }
        }
        putStyle(t.style(), m);
        if (!t.children().isEmpty()) {
            List<Object> extra = new ArrayList<>(t.children().size());
            for (Text c : t.children()) extra.add(toTag(c));
            m.put("extra", list(extra));
        }
        return m;
    }

    /** ResolvableProfile 저장 꼴의 칸들(바닐라 칸 순서). JSON 쓰기와 같이 쓴다. */
    static org.domi.furnace.api.nbt.NbtCompound profileFields(Content.Profile p) {
        org.domi.furnace.api.nbt.NbtCompound c = new org.domi.furnace.api.nbt.NbtCompound();
        int[] id = p.id() == null ? null : TextJson.uuidInts(p.id());
        if (id != null && p.name() != null) {
            c.put("id", id);
            c.put("name", p.name());
        } else {
            if (p.name() != null) c.put("name", p.name());
            if (id != null) c.put("id", id);
        }
        if (!p.properties().isEmpty()) {
            org.domi.furnace.api.nbt.NbtList list = new org.domi.furnace.api.nbt.NbtList();
            for (var prop : p.properties()) {
                org.domi.furnace.api.nbt.NbtCompound e = new org.domi.furnace.api.nbt.NbtCompound();
                e.put("name", prop.name());
                e.put("value", prop.value());
                if (prop.signature() != null) e.put("signature", prop.signature());
                list.add(e);
            }
            c.put("properties", list);
        }
        if (p.texture() != null) c.put("texture", p.texture());
        if (p.cape() != null) c.put("cape", p.cape());
        if (p.elytra() != null) c.put("elytra", p.elytra());
        if (p.model() != null) c.put("model", p.model());
        return c;
    }

    private static Object argTag(Object a) {
        if (a instanceof Text t) return toTag(t);
        if (a instanceof Boolean b) return (byte) (b ? 1 : 0);
        return a;   // String·Integer·Long·Float·Double·Short·Byte
    }

    private static void putStyle(Style s, Map<String, Object> m) {
        if (s.isEmpty()) return;
        if (s.color() != null) m.put("color", s.color().serialize());
        if (s.shadowColor() != null) m.put("shadow_color", s.shadowColor());
        bool("bold", s.decoration(TextDecoration.BOLD), m);
        bool("italic", s.decoration(TextDecoration.ITALIC), m);
        bool("underlined", s.decoration(TextDecoration.UNDERLINED), m);
        bool("strikethrough", s.decoration(TextDecoration.STRIKETHROUGH), m);
        bool("obfuscated", s.decoration(TextDecoration.OBFUSCATED), m);
        if (s.clickEvent() != null) {
            ClickEvent ev = s.clickEvent();
            Map<String, Object> c = new HashMap<>();
            c.put(ev.action().field(), switch (ev.action()) {
                case CHANGE_PAGE -> TextJson.page(ev.value());
                case SHOW_DIALOG -> fromNbt(TextJson.snbtOr(ev.value(), ev.value()));
                default -> ev.value();
            });
            if (ev.action() == ClickEvent.Action.CUSTOM && ev.payload() != null) c.put("payload", fromNbt(TextJson.snbtOr(ev.payload(), ev.payload())));
            c.put("action", ev.action().key());
            m.put("click_event", c);
        }
        if (s.hoverEvent() != null) {
            Map<String, Object> h = new HashMap<>();
            switch (s.hoverEvent()) {
                case HoverEvent.ShowText st -> h.put("value", toTag(st.text()));
                case HoverEvent.ShowItem si -> {
                    h.put("id", si.item());
                    h.put("count", si.count());
                    Object comps = componentsTag(si.components());
                    if (comps != null) h.put("components", comps);   // 빈 패치면 빠진다
                }
                case HoverEvent.ShowEntity se -> {
                    h.put("id", se.type());
                    h.put("uuid", TextJson.uuidInts(se.id()));
                    if (se.name() != null) h.put("name", toTag(se.name()));
                }
            }
            h.put("action", s.hoverEvent().action());
            m.put("hover_event", h);
        }
        if (s.insertion() != null) m.put("insertion", s.insertion());
        if (s.font() != null) m.put("font", s.font());
    }

    private static void bool(String name, TriState v, Map<String, Object> m) {
        if (v != TriState.NOT_SET) m.put(name, (byte) (v == TriState.TRUE ? 1 : 0));
    }

    /** NbtOps 리스트 수집: 모두 같은 종류면 그 종류, 섞이면 compound 가 아닌 원소(와 감싸개처럼 보이는 compound)를 감싼다. */
    private static ListTag list(List<Object> items) {
        if (items.isEmpty()) return new ListTag(END, items);
        byte type = typeOf(items.get(0));
        boolean same = true;
        for (Object o : items) if (typeOf(o) != type) { same = false; break; }
        if (same) return new ListTag(type, items);
        List<Object> wrapped = new ArrayList<>(items.size());
        for (Object o : items) {
            if (o instanceof Map<?, ?> c && !isWrapper(c)) {
                wrapped.add(c);
            } else {
                Wrapper w = new Wrapper();
                w.put("", o);
                wrapped.add(w);
            }
        }
        return new ListTag(COMPOUND, wrapped);
    }

    /** show_item 의 컴포넌트 패치(SNBT) → 태그 트리. 없거나 빈 묶음·읽을 수 없는 글이면 null. */
    static Object componentsTag(String snbt) {
        if (snbt == null || snbt.isBlank()) return null;
        Object v;
        try {
            v = org.domi.furnace.api.nbt.Snbt.parse(snbt);
        } catch (RuntimeException e) {
            return null;
        }
        if (!(v instanceof org.domi.furnace.api.nbt.NbtCompound c) || c.keys().isEmpty()) return null;
        return fromNbt(c);
    }

    /** API NBT 값 → 이 인코더의 태그 트리(묶음은 HashMap, 리스트는 ListTag, 배열은 배열 태그). */
    private static Object fromNbt(Object v) {
        return switch (v) {
            case org.domi.furnace.api.nbt.NbtCompound c -> {
                Map<String, Object> m = new HashMap<>();
                for (var e : c.entries()) m.put(e.getKey(), fromNbt(e.getValue()));
                yield m;
            }
            case org.domi.furnace.api.nbt.NbtList l -> {
                List<Object> items = new ArrayList<>(l.size());
                for (Object o : l.values()) items.add(fromNbt(o));
                yield new ListTag((byte) l.elementType().id(), items);
            }
            case byte[] a -> new ListTag(BYTE_ARRAY, List.of(a));
            case long[] a -> new ListTag(LONG_ARRAY, List.of(a));
            default -> v;   // 수·문자열·int[]
        };
    }

    private static boolean isWrapper(Map<?, ?> c) { return c.size() == 1 && c.containsKey(""); }

    // ------------------------------------------------------------------ 태그 트리 → 바이트

    private static byte typeOf(Object v) {
        if (v instanceof Byte) return BYTE;
        if (v instanceof Short) return SHORT;
        if (v instanceof Integer) return INT;
        if (v instanceof Long) return LONG;
        if (v instanceof Float) return FLOAT;
        if (v instanceof Double) return DOUBLE;
        if (v instanceof String) return STRING;
        if (v instanceof ListTag l) return l.type() == BYTE_ARRAY || l.type() == INT_ARRAY || l.type() == LONG_ARRAY ? l.type() : LIST;
        if (v instanceof Map) return COMPOUND;
        if (v instanceof int[]) return INT_ARRAY;
        throw new IllegalArgumentException("value that cannot be written as NBT: " + v);
    }

    private static void writePayload(DataOutputStream out, Object v) throws IOException {
        switch (v) {
            case Byte b -> out.writeByte(b);
            case Short s -> out.writeShort(s);
            case Integer i -> out.writeInt(i);
            case Long l -> out.writeLong(l);
            case Float f -> out.writeFloat(f);
            case Double d -> out.writeDouble(d);
            case String s -> out.writeUTF(s);
            case int[] a -> {
                out.writeInt(a.length);
                for (int x : a) out.writeInt(x);
            }
            case ListTag l when l.type() == BYTE_ARRAY -> {
                byte[] a = (byte[]) l.items().get(0);
                out.writeInt(a.length);
                out.write(a);
            }
            case ListTag l when l.type() == INT_ARRAY -> writePayload(out, l.items().get(0));
            case ListTag l when l.type() == LONG_ARRAY -> {
                long[] a = (long[]) l.items().get(0);
                out.writeInt(a.length);
                for (long x : a) out.writeLong(x);
            }
            case ListTag l -> {
                out.writeByte(l.type());
                out.writeInt(l.items().size());
                for (Object o : l.items()) writePayload(out, o);
            }
            case Map<?, ?> m -> {
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    out.writeByte(typeOf(e.getValue()));
                    out.writeUTF((String) e.getKey());
                    writePayload(out, e.getValue());
                }
                out.writeByte(END);
            }
            default -> throw new IllegalArgumentException("value that cannot be written as NBT: " + v);
        }
    }
}
