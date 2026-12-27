// SNBT 읽기 — 바닐라 TagParser(1.21.1) 규칙: 따옴표 없는 값은 수 접미사(b s l f d)·소수점·true/false 로 종류를 정하고,
// 범위를 넘거나 수 모양이 아니면 문자열. 리스트 원소는 같은 종류여야 하고, [B; …] [I; …] [L; …] 는 배열.
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.nbt.TagParser")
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
        Snbt p = new Snbt(s);
        Object v = p.value();
        p.ws();
        if (p.i != s.length()) throw p.error("Unexpected trailing data");
        return v;
    }

    /** 앞에서부터 태그 하나를 읽고 끝 위치를 돌려준다(명령 인자처럼 뒤에 다른 글자가 이어질 때). */
    public static Object parsePrefix(String s, int start, int[] end) {
        Snbt p = new Snbt(s);
        p.i = start;
        Object v = p.value();
        end[0] = p.i;
        return v;
    }

    private CodecException error(String msg) { return new CodecException(msg + " at position " + i + ": " + context()); }

    private String context() {
        int from = Math.max(0, i - 10); // Brigadier CONTEXT_AMOUNT = 10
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
    static Object type(String u) {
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
        // 바닐라 readList: '[' 뒤 두 번째 글자가 따옴표가 아니고 세 번째가 ';' 이면 배열(공백은 건너뛰지 않는다)
        if (i + 2 < s.length() && s.charAt(i + 1) != '"' && s.charAt(i + 1) != '\'' && s.charAt(i + 2) == ';') return arrayTag();
        if (++depth > MAX_DEPTH) throw error("Too deep");
        expect('[');
        ws();
        if (i >= s.length()) throw error("Expected value");
        List<Object> items = new ArrayList<>();
        byte type = NbtIo.TAG_END;
        String typeName = null;
        while (i < s.length() && s.charAt(i) != ']') {
            int start = i;
            Object v = value();
            byte t = NbtVals.typeOf(v);
            if (type == NbtIo.TAG_END) { type = t; typeName = prettyName(v); }
            else if (t != type) { i = start; throw error("Can't insert " + prettyName(v) + " into list of " + typeName); }
            items.add(v);
            if (!separator()) break;
            if (i >= s.length()) throw error("Expected value");
        }
        expect(']');
        depth--;
        NbtList l = new NbtList(type);
        for (Object o : items) l.add(o);
        return l;
    }

    /** 바닐라 readArrayTag: 배열 종류 글자는 대문자 B·L·I 만, 원소는 그 배열의 원소 종류와 정확히 같아야 한다(수를 넓히지 않는다). */
    private Object arrayTag() {
        expect('[');
        int letterAt = i;
        char t = s.charAt(i);
        i += 2;
        ws();
        if (i >= s.length()) throw error("Expected value");
        switch (t) {
            case 'B' -> { return array(t, "TAG_Byte_Array"); }
            case 'L' -> { return array(t, "TAG_Long_Array"); }
            case 'I' -> { return array(t, "TAG_Int_Array"); }
            default -> { i = letterAt; throw error("Invalid array type '" + t + "'"); }
        }
    }

    private Object array(char t, String arrayName) {
        List<Object> items = new ArrayList<>();
        while (i < s.length() && s.charAt(i) != ']') {
            int start = i;
            Object v = value();
            boolean ok = switch (t) {
                case 'B' -> v instanceof Byte;
                case 'I' -> v instanceof Integer;
                default -> v instanceof Long;
            };
            if (!ok) { i = start; throw error("Can't insert " + prettyName(v) + " into " + arrayName); }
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

    /** 바닐라 TagType.getPrettyName(오류 문구에 쓰인다). */
    private static String prettyName(Object v) {
        return switch (v) {
            case Byte x -> "TAG_Byte";
            case Short x -> "TAG_Short";
            case Integer x -> "TAG_Int";
            case Long x -> "TAG_Long";
            case Float x -> "TAG_Float";
            case Double x -> "TAG_Double";
            case String x -> "TAG_String";
            case byte[] x -> "TAG_Byte_Array";
            case int[] x -> "TAG_Int_Array";
            case long[] x -> "TAG_Long_Array";
            case NbtList x -> "TAG_List";
            default -> "TAG_Compound";
        };
    }

    // ------------------------------------------------------------------ JSON 꼴 → NBT (JsonOps → NbtOps 변환)

    /** JSON 꼴 값(Map·List·String·Boolean·수)을 NBT 값으로. NBT 값은 그대로. */
    public static Object fromJsonLike(Object v) {
        if (v instanceof NbtCompound || v instanceof NbtList || v instanceof byte[] || v instanceof int[] || v instanceof long[]) return v;
        if (v instanceof Map<?, ?> m) {
            NbtCompound c = new NbtCompound();
            for (var e : m.entrySet()) c.put((String) e.getKey(), fromJsonLike(e.getValue()));
            return c;
        }
        if (v instanceof List<?> l) {
            List<Object> tags = new ArrayList<>(l.size());
            for (Object o : l) tags.add(fromJsonLike(o));
            return NbtVals.list(tags);
        }
        if (v instanceof Boolean b) return (byte) (b ? 1 : 0);
        if (v instanceof Number n) return narrow(n);
        if (v instanceof String) return v;
        throw new CodecException("Can't convert to NBT: " + Val.describe(v));
    }

    /** JsonOps.convertTo(NbtOps) 의 수 좁히기: 정수는 byte → short → int → long 중 맞는 가장 작은 것, 소수는 (float)d == d 면 float. */
    static Object narrow(Number n) {
        if (n instanceof Byte || n instanceof Short || n instanceof Float) return n;
        double d = n.doubleValue();
        boolean integral = n instanceof Integer || n instanceof Long || d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 9.2e18;
        if (integral) {
            long l = n instanceof Long x ? x : (n instanceof Integer i ? i : (long) d);
            if (l == (byte) l) return (byte) l;
            if (l == (short) l) return (short) l;
            if (l == (int) l) return (int) l;
            return l;
        }
        return (float) d == d ? (Object) (float) d : (Object) d;
    }

    // ------------------------------------------------------------------ 쓰기(바닐라 SnbtPrinter 가 아닌 Tag.toString 꼴)

    /** Tag.getAsString: 글자는 그대로, 그 밖은 SNBT. */
    public static String asString(Object v) { return v instanceof String s ? s : write(v); }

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
            case org.domi.furnace.server.net.io.nbt.NbtArray a -> write(a.toArray(), b);
            case NbtList l -> {
                b.append('[');
                for (int k = 0; k < l.size(); k++) { if (k > 0) b.append(','); write(l.get(k), b); }
                b.append(']');
            }
            case NbtCompound c -> {
                b.append('{');
                java.util.List<String> keys = new ArrayList<>(c.tags().keySet());
                java.util.Collections.sort(keys);
                boolean first = true;
                for (String k : keys) {
                    if (!first) b.append(',');
                    first = false;
                    if (simpleKey(k)) b.append(k);
                    else quote(k, b);
                    b.append(':');
                    write(c.tags().get(k), b);
                }
                b.append('}');
            }
            default -> throw new IllegalArgumentException("not an NBT value: " + v);
        }
    }

    /** quote 의 공개판(명령 출력용). */
    public static void quoteString(String s, StringBuilder out) { quote(s, out); }

    /** 바닐라 StringTag.quoteAndEscape: 작은따옴표/큰따옴표 중 내용에 덜 걸리는 쪽. */
    static void quote(String s, StringBuilder out) {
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
