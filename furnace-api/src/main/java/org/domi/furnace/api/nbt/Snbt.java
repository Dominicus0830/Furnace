// SNBT 읽기·쓰기. 바닐라 TagParser·Tag.toString(1.21.1) 규칙을 따르며, 서버 내부 item/Snbt 와 같은 결과를 낸다.
// 읽기: 따옴표 없는 값은 수 접미사(b s l f d)·소수점·true/false 로 종류를 정하고, 수 모양이 아니거나 범위를 넘으면 문자열.
// 쓰기: 한 줄, 묶음 키는 정렬, 따옴표는 내용에 덜 걸리는 쪽.
package org.domi.furnace.api.nbt;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class Snbt {

    private static final Pattern DOUBLE_NS = Pattern.compile("[-+]?(?:[0-9]+[.]|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOUBLE = Pattern.compile("[-+]?(?:[0-9]+[.]?|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?d", Pattern.CASE_INSENSITIVE);
    private static final Pattern FLOAT = Pattern.compile("[-+]?(?:[0-9]+[.]?|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?f", Pattern.CASE_INSENSITIVE);
    private static final int MAX_DEPTH = 512;

    private final String s;
    private int i;
    private int depth;

    private Snbt(String s) { this.s = s; }

    /** 태그 하나(앞뒤 공백 허용, 뒤에 남는 글자가 있으면 오류). */
    public static Object parse(String s) {
        java.util.Objects.requireNonNull(s, "snbt");
        Snbt p = new Snbt(s);
        Object v = p.value();
        p.ws();
        if (p.i != s.length()) throw p.error("Unexpected trailing data");
        return v;
    }

    /** {@link #readCompound} 결과: 읽은 묶음과 그 뒤 첫 글자 위치. */
    public record Prefix(NbtCompound value, int end) {}

    /**
     * 바닐라 TagParser(StringReader).readStruct 처럼 from 부터 공백을 건너 묶음({…}) 하나만 읽고, 그 뒤 글자는 남긴다(블록 상태 글 "stone{…}" 꼴).
     * 틀리면 {@link SnbtParseException}(위치는 전체 글 기준).
     */
    public static Prefix readCompound(String s, int from) {
        java.util.Objects.requireNonNull(s, "snbt");
        Snbt p = new Snbt(s);
        p.i = from;
        NbtCompound c = (NbtCompound) p.compound();
        return new Prefix(c, p.i);
    }

    /** {@link #readValue} 결과: 읽은 태그 값과 그 뒤 첫 글자 위치. */
    public record ValuePrefix(Object value, int end) {}

    /** 바닐라 TagParser(StringReader).readValue 처럼 from 부터 공백을 건너 태그 하나만 읽고, 그 뒤 글자는 남긴다. 틀리면 {@link SnbtParseException}. */
    public static ValuePrefix readValue(String s, int from) {
        java.util.Objects.requireNonNull(s, "snbt");
        Snbt p = new Snbt(s);
        p.i = from;
        Object v = p.value();
        return new ValuePrefix(v, p.i);
    }

    private SnbtParseException error(String msg) { return new SnbtParseException(msg + " at position " + i + ": " + context(), i, msg); }

    private String context() {
        int from = Math.max(0, i - 35);
        return (from > 0 ? "..." : "") + s.substring(from, Math.min(s.length(), i)) + "<--[HERE]";
    }

    private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

    private boolean peek(char c) { ws(); return i < s.length() && s.charAt(i) == c; }

    private void expect(char c) {
        ws();
        if (i >= s.length() || s.charAt(i) != c) throw error("Expected '" + c + "'");
        i++;
    }

    private Object value() {
        ws();
        if (i >= s.length()) throw error("Expected value");
        char c = s.charAt(i);
        if (c == '{') return compound();
        if (c == '[') return listOrArray();
        return typedValue();
    }

    private Object compound() {
        if (++depth > MAX_DEPTH) throw error("Too deep");
        expect('{');
        NbtCompound c = new NbtCompound();
        ws();
        while (i < s.length() && s.charAt(i) != '}') {
            int start = i;
            String key = key();
            if (key.isEmpty()) { i = start; throw error("Expected key"); }
            expect(':');
            c.put(key, value());
            if (!separator()) break;
            if (i >= s.length()) throw error("Expected key");
        }
        expect('}');
        depth--;
        return c;
    }

    private boolean separator() {
        ws();
        if (i < s.length() && s.charAt(i) == ',') { i++; ws(); return true; }
        return false;
    }

    private String key() {
        ws();
        if (i < s.length() && (s.charAt(i) == '"' || s.charAt(i) == '\'')) return quoted();
        return unquoted();
    }

    private static boolean unquotedChar(char c) {
        return c >= '0' && c <= '9' || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c == '_' || c == '-' || c == '.' || c == '+';
    }

    private String unquoted() {
        int start = i;
        while (i < s.length() && unquotedChar(s.charAt(i))) i++;
        return s.substring(start, i);
    }

    private String quoted() {
        char q = s.charAt(i++);
        StringBuilder b = new StringBuilder();
        boolean esc = false;
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (esc) {
                if (c != q && c != '\\') { i--; throw error("Invalid escape sequence '\\" + c + "' in quoted string"); }
                b.append(c);
                esc = false;
            } else if (c == '\\') esc = true;
            else if (c == q) return b.toString();
            else b.append(c);
        }
        throw error("Unclosed quoted string");
    }

    private Object typedValue() {
        ws();
        int start = i;
        if (s.charAt(i) == '"' || s.charAt(i) == '\'') return quoted();
        String u = unquoted();
        if (u.isEmpty()) { i = start; throw error("Expected value"); }
        return type(u);
    }

    /** 바닐라 TagParser.type: 수 모양이면 그 종류, 아니면 문자열. */
    private static Object type(String u) {
        if (u.isEmpty()) return u;
        char head = u.charAt(0);
        if (head > '9' || head < '+') {   // 수는 부호·숫자·점으로만 시작한다 — 낱말에 정규식을 돌리지 않는다
            if ("true".equalsIgnoreCase(u)) return (byte) 1;
            if ("false".equalsIgnoreCase(u)) return (byte) 0;
            return u;
        }
        int last = u.length() - 1;
        try {
            // 종류는 마지막 글자가 정한다(정규식마다 끝 글자가 정해져 있다)
            switch (u.charAt(last)) {
                case 'f', 'F' -> { if (FLOAT.matcher(u).matches()) return Float.parseFloat(u.substring(0, last)); }
                case 'b', 'B' -> { if (integer(u, last)) return Byte.parseByte(u.substring(0, last)); }
                case 'l', 'L' -> { if (integer(u, last)) return Long.parseLong(u.substring(0, last)); }
                case 's', 'S' -> { if (integer(u, last)) return Short.parseShort(u.substring(0, last)); }
                case 'd', 'D' -> { if (DOUBLE.matcher(u).matches()) return Double.parseDouble(u.substring(0, last)); }
                default -> {
                    if (integer(u, last + 1)) return Integer.parseInt(u);
                    if (DOUBLE_NS.matcher(u).matches()) return Double.parseDouble(u);
                }
            }
        } catch (NumberFormatException ignored) {
            // 범위를 넘는 수는 문자열로 남는다(바닐라와 같다)
        }
        return u;
    }

    /** {@code [-+]?(?:0|[1-9][0-9]*)} 가 u 의 처음부터 end 앞까지 맞는가. */
    private static boolean integer(String u, int end) {
        int k = u.charAt(0) == '-' || u.charAt(0) == '+' ? 1 : 0;
        if (k >= end) return false;
        if (u.charAt(k) == '0') return k + 1 == end;
        for (; k < end; k++) if (u.charAt(k) < '0' || u.charAt(k) > '9') return false;
        return true;
    }

    private static boolean simpleKey(String k) {
        for (int j = 0; j < k.length(); j++) if (!unquotedChar(k.charAt(j))) return false;
        return !k.isEmpty();
    }

    private Object listOrArray() {
        // 바닐라 readValue: "[" 뒤 둘째 글자가 따옴표가 아니고 셋째가 ";" 이면 배열
        if (i + 2 < s.length() && s.charAt(i + 1) != '"' && s.charAt(i + 1) != '\'' && s.charAt(i + 2) == ';') return array();
        if (++depth > MAX_DEPTH) throw error("Too deep");
        expect('[');
        ws();
        if (i >= s.length()) throw error("Expected value");
        List<Object> items = new ArrayList<>();
        boolean mixed = false;
        while (s.charAt(i) != ']') {
            Object v = value();
            if (!items.isEmpty() && NbtType.of(v) != NbtType.of(items.get(0))) mixed = true;
            items.add(v);
            if (!separator()) break;
            if (i >= s.length()) throw error("Expected value");
        }
        expect(']');
        depth--;
        NbtList l = new NbtList();
        // 1.21.5+: 종류가 섞인 목록은 compound 가 아닌 원소를 {"":값} 으로 감싸 담는다(바닐라 ListTag 의 저장 꼴)
        for (Object o : items) l.add(mixed && !(o instanceof NbtCompound) ? new NbtCompound().put("", o) : o);
        return l;
    }

    /** 바닐라 readArrayTag·readArray: 종류 글자는 대문자 B·I·L 만, 원소는 그 종류와 정확히 같아야 한다(예 [I;1b] 는 오류). */
    private Object array() {
        expect('[');
        int typeAt = i;
        char t = s.charAt(i++);
        i++;
        ws();
        if (i >= s.length()) throw error("Expected value");
        NbtType element = switch (t) {
            case 'B' -> NbtType.BYTE;
            case 'L' -> NbtType.LONG;
            case 'I' -> NbtType.INT;
            default -> { i = typeAt; throw error("Invalid array type '" + t + "'"); }
        };
        NbtType arrayType = t == 'B' ? NbtType.BYTE_ARRAY : t == 'L' ? NbtType.LONG_ARRAY : NbtType.INT_ARRAY;
        List<Object> items = new ArrayList<>();
        while (s.charAt(i) != ']') {
            int start = i;
            Object v = value();
            NbtType vt = NbtType.of(v);
            if (vt != element) { i = start; throw error("Can't insert " + prettyName(vt) + " into " + prettyName(arrayType)); }
            items.add(v);
            if (!separator()) break;
            if (i >= s.length()) throw error("Expected value");
        }
        expect(']');
        switch (t) {
            case 'B' -> { byte[] a = new byte[items.size()]; for (int k = 0; k < a.length; k++) a[k] = (Byte) items.get(k); return a; }
            case 'I' -> { int[] a = new int[items.size()]; for (int k = 0; k < a.length; k++) a[k] = (Integer) items.get(k); return a; }
            default -> { long[] a = new long[items.size()]; for (int k = 0; k < a.length; k++) a[k] = (Long) items.get(k); return a; }
        }
    }

    /** 바닐라 TagType.getPrettyName(예 "TAG_Int_Array") — 오류 문구에 쓴다. */
    private static String prettyName(NbtType t) {
        return switch (t) {
            case END -> "TAG_End";
            case BYTE -> "TAG_Byte";
            case SHORT -> "TAG_Short";
            case INT -> "TAG_Int";
            case LONG -> "TAG_Long";
            case FLOAT -> "TAG_Float";
            case DOUBLE -> "TAG_Double";
            case BYTE_ARRAY -> "TAG_Byte_Array";
            case STRING -> "TAG_String";
            case LIST -> "TAG_List";
            case COMPOUND -> "TAG_Compound";
            case INT_ARRAY -> "TAG_Int_Array";
            case LONG_ARRAY -> "TAG_Long_Array";
        };
    }

    // ------------------------------------------------------------------ 쓰기(바닐라 SnbtPrinter 가 아닌 Tag.toString 꼴)

    /** 바닐라 Tag.toString(StringTagVisitor) 과 같은 한 줄 SNBT. */
    public static String write(Object v) {
        StringBuilder b = new StringBuilder();
        write(v, b);
        return b.toString();
    }


    private static void write(Object v, StringBuilder b) {
        switch (v) {
            case Byte x -> b.append(x).append('b');
            case Short x -> b.append(x).append('s');
            case Integer x -> b.append(x);
            case Long x -> b.append(x).append('L');
            case Float x -> b.append(x).append('f');
            case Double x -> b.append(x).append('d');
            case String x -> quote(x, b);
            case byte[] a -> { b.append("[B;"); for (int k = 0; k < a.length; k++) { if (k > 0) b.append(','); b.append(a[k]).append('B'); } b.append(']'); }
            case int[] a -> { b.append("[I;"); for (int k = 0; k < a.length; k++) { if (k > 0) b.append(','); b.append(a[k]); } b.append(']'); }
            case long[] a -> { b.append("[L;"); for (int k = 0; k < a.length; k++) { if (k > 0) b.append(','); b.append(a[k]).append('L'); } b.append(']'); }
            case NbtList l -> {
                b.append('[');
                for (int k = 0; k < l.size(); k++) {
                    if (k > 0) b.append(',');
                    // 섞인 목록을 담느라 {"":값} 으로 감싼 원소는 벗겨 쓴다(바닐라 SNBT 는 빈 키를 읽지 않는다).
                    // 글 쓰기 전용 리스트(forPrinting, 원소 종류 END)는 담긴 그대로 찍는다
                    Object e = l.get(k);
                    write(l.elementType() != NbtType.END && e instanceof NbtCompound w && w.keys().size() == 1 && w.keys().contains("") ? w.get("") : e, b);
                }
                b.append(']');
            }
            case NbtCompound c -> {
                b.append('{');
                java.util.List<String> keys = new ArrayList<>(c.keys());
                java.util.Collections.sort(keys);
                boolean first = true;
                for (String k : keys) {
                    if (!first) b.append(',');
                    first = false;
                    if (simpleKey(k)) b.append(k);
                    else quote(k, b);
                    b.append(':');
                    write(c.get(k), b);
                }
                b.append('}');
            }
            default -> throw new IllegalArgumentException("not an NBT value: " + v);
        }
    }

    /** 바닐라 StringTag.quoteAndEscape: 작은따옴표/큰따옴표 중 내용에 덜 걸리는 쪽. */
    private static void quote(String s, StringBuilder out) {
        StringBuilder b = new StringBuilder(" ");
        char q = 0;
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            if (c == '\\') b.append('\\');
            else if (c == '"' || c == '\'') {
                if (q == 0) q = c == '"' ? '\'' : '"';
                if (q == c) b.append('\\');
            }
            b.append(c);
        }
        if (q == 0) q = '"';
        b.setCharAt(0, q);
        b.append(q);
        out.append(b);
    }
}
