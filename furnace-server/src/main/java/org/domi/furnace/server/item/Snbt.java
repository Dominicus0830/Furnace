// SNBT 글 — 읽기는 TagParser(바닐라 1.21.8 문법), 쓰기는 바닐라 Tag.toString(StringTagVisitor), JSON 꼴 값 바꾸기.
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.command.arguments.snbt.SnbtGrammar;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.nbt.StringTagVisitor")
public final class Snbt {

    private Snbt() {}

    /** 태그 하나(앞뒤 공백 허용, 뒤에 남는 글자가 있으면 오류). 읽기는 {@link TagParser}. */
    public static Object parse(String s) {
        try {
            return TagParser.parseFully(new StringReader(s));
        } catch (CommandSyntaxException e) {
            throw new CodecException(e.getMessage());
        }
    }

    /** 앞에서부터 태그 하나를 읽고 끝 위치를 돌려준다(명령 인자처럼 뒤에 다른 글자가 이어질 때). */
    public static Object parsePrefix(String s, int start, int[] end) {
        StringReader reader = new StringReader(s);
        reader.setCursor(start);
        try {
            Object v = TagParser.parseAsArgument(reader);
            end[0] = reader.getCursor();
            return v;
        } catch (CommandSyntaxException e) {
            throw new CodecException(e.getMessage());
        }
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
                    if (unquotedKey(k)) b.append(k);
                    else quote(k, b);
                    b.append(':');
                    write(c.tags().get(k), b);
                }
                b.append('}');
            }
            default -> throw new IllegalArgumentException("not an NBT value: " + v);
        }
    }

    private static final Pattern UNQUOTED_KEY = Pattern.compile("[A-Za-z._]+[A-Za-z0-9._+-]*");

    /** 바닐라 handleKeyEscape: 따옴표 없이 적을 수 있는 이름(true·false 는 따옴표). */
    private static boolean unquotedKey(String k) {
        return !k.equalsIgnoreCase("true") && !k.equalsIgnoreCase("false") && UNQUOTED_KEY.matcher(k).matches();
    }

    /** quote 의 공개판(명령 출력용). */
    public static void quoteString(String s, StringBuilder out) { quote(s, out); }

    /** 바닐라 StringTag.quoteAndEscape: 작은따옴표/큰따옴표 중 내용에 덜 걸리는 쪽. */
    static void quote(String s, StringBuilder out) {
        StringBuilder b = new StringBuilder(" ");
        char q = 0;
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            if (c == '\\') b.append("\\\\");
            else if (c == '"' || c == '\'') {
                if (q == 0) q = c == '"' ? '\'' : '"';
                if (q == c) b.append('\\');
                b.append(c);
            } else {
                String escaped = SnbtGrammar.escapeControlCharacters(c);
                if (escaped != null) b.append('\\').append(escaped);
                else b.append(c);
            }
        }
        if (q == 0) q = '"';
        b.setCharAt(0, q);
        b.append(q);
        out.append(b);
    }
}
