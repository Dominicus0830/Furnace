// 바닐라 1.20.1 JSON 직렬화(Component.Serializer, Gson disableHtmlEscaping)와 같은 문자열을 만든다. 패킷의 글도 이 문자열이다.
// 늘 객체로 쓴다(글자만 있어도 {"text":…}). 스타일, extra, 내용 순이다.
// 스타일 안은 bold, italic, underlined, strikethrough, obfuscated, color, insertion, clickEvent, hoverEvent, font 순이다.
package org.domi.furnace.api.text;

import java.util.List;
import java.util.UUID;

final class TextJson {

    private TextJson() {}

    static String encode(Text t) {
        StringBuilder sb = new StringBuilder(64);
        writeText(t, sb);
        return sb.toString();
    }

    private static void writeText(Text t, StringBuilder sb) {
        sb.append('{');
        boolean[] first = {true};
        writeStyle(t.style(), first, sb);
        if (!t.children().isEmpty()) {
            field("extra", first, sb);
            writeList(t.children(), sb);
        }
        switch (t.content()) {
            case Content.Literal l -> { field("text", first, sb); quote(l.text(), sb); }
            case Content.Translatable tr -> {
                field("translate", first, sb);
                quote(tr.key(), sb);
                if (tr.fallback() != null) { field("fallback", first, sb); quote(tr.fallback(), sb); }
                if (!tr.args().isEmpty()) {
                    field("with", first, sb);
                    sb.append('[');
                    for (int i = 0; i < tr.args().size(); i++) {
                        if (i > 0) sb.append(',');
                        Object a = tr.args().get(i);
                        if (a instanceof Text x) writeText(x, sb);
                        else quote(String.valueOf(a), sb);   // 수·참거짓도 문자열로
                    }
                    sb.append(']');
                }
            }
            case Content.Score s -> {
                field("score", first, sb);
                sb.append("{\"name\":");
                quote(s.name(), sb);
                sb.append(",\"objective\":");
                quote(s.objective(), sb);
                sb.append('}');
            }
            case Content.Selector s -> {
                field("selector", first, sb);
                quote(s.pattern(), sb);
                if (s.separator() != null) { field("separator", first, sb); writeText(s.separator(), sb); }
            }
            case Content.Keybind k -> { field("keybind", first, sb); quote(k.keybind(), sb); }
            case Content.Nbt n -> {
                field("nbt", first, sb);
                quote(n.path(), sb);
                field("interpret", first, sb);
                sb.append(n.interpret());
                if (n.separator() != null) { field("separator", first, sb); writeText(n.separator(), sb); }
                switch (n.source()) {
                    case Content.NbtSource.Block b -> { field("block", first, sb); quote(b.pos(), sb); }
                    case Content.NbtSource.Entity e -> { field("entity", first, sb); quote(e.selector(), sb); }
                    case Content.NbtSource.Storage st -> { field("storage", first, sb); quote(st.id(), sb); }
                }
            }
        }
        sb.append('}');
    }

    private static void writeList(List<Text> list, StringBuilder sb) {
        sb.append('[');
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            writeText(list.get(i), sb);
        }
        sb.append(']');
    }

    /** 스타일만의 JSON 객체(바닐라 Style.Serializer). */
    static String encodeStyle(Style s) {
        StringBuilder sb = new StringBuilder("{");
        writeStyle(s, new boolean[] {true}, sb);
        return sb.append('}').toString();
    }

    private static void writeStyle(Style s, boolean[] first, StringBuilder sb) {
        if (s.isEmpty()) return;
        bool("bold", s.decoration(TextDecoration.BOLD), first, sb);
        bool("italic", s.decoration(TextDecoration.ITALIC), first, sb);
        bool("underlined", s.decoration(TextDecoration.UNDERLINED), first, sb);
        bool("strikethrough", s.decoration(TextDecoration.STRIKETHROUGH), first, sb);
        bool("obfuscated", s.decoration(TextDecoration.OBFUSCATED), first, sb);
        if (s.color() != null) { field("color", first, sb); quote(s.color().serialize(), sb); }
        if (s.insertion() != null) { field("insertion", first, sb); quote(s.insertion(), sb); }
        if (s.clickEvent() != null) {
            field("clickEvent", first, sb);
            sb.append("{\"action\":");
            quote(s.clickEvent().action().key(), sb);
            sb.append(",\"value\":");
            quote(s.clickEvent().value(), sb);
            sb.append('}');
        }
        if (s.hoverEvent() != null) {
            field("hoverEvent", first, sb);
            sb.append("{\"action\":");
            quote(s.hoverEvent().action(), sb);
            sb.append(",\"contents\":");
            switch (s.hoverEvent()) {
                case HoverEvent.ShowText st -> writeText(st.text(), sb);
                case HoverEvent.ShowItem si -> {
                    sb.append("{\"id\":");
                    quote(si.item(), sb);
                    if (si.count() != 1) sb.append(",\"count\":").append(si.count());
                    if (si.tag() != null) { sb.append(",\"tag\":"); quote(si.tag(), sb); }
                    sb.append('}');
                }
                case HoverEvent.ShowEntity se -> {
                    sb.append("{\"type\":");
                    quote(se.type(), sb);
                    sb.append(",\"id\":");
                    quote(se.id().toString(), sb);
                    if (se.name() != null) { sb.append(",\"name\":"); writeText(se.name(), sb); }
                    sb.append('}');
                }
            }
            sb.append('}');
        }
        if (s.font() != null) { field("font", first, sb); quote(s.font(), sb); }
    }

    static int[] uuidInts(UUID id) {
        long m = id.getMostSignificantBits(), l = id.getLeastSignificantBits();
        return new int[]{(int) (m >> 32), (int) m, (int) (l >> 32), (int) l};
    }

    private static void bool(String name, TriState v, boolean[] first, StringBuilder sb) {
        if (v == TriState.NOT_SET) return;
        field(name, first, sb);
        sb.append(v == TriState.TRUE);
    }

    private static void field(String name, boolean[] first, StringBuilder sb) {
        if (!first[0]) sb.append(',');
        first[0] = false;
        sb.append('"').append(name).append("\":");
    }

    /** Gson(disableHtmlEscaping) 문자열 이스케이프. */
    static void quote(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case ' ' -> sb.append("\\u2028");
                case ' ' -> sb.append("\\u2029");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append('"');
    }
}
