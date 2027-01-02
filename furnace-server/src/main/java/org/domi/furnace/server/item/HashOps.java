// 컴포넌트 값의 CRC32C 해시 — 바닐라 HashOps(CRC32C) 가 저장 코덱을 돌려 만드는 값과 같다.
// 정규 값은 수의 타입(int·float·byte …)이 저장 코덱과 같으므로 값 나무를 그대로 훑으면 된다. 맵은 (키 해시, 값 해시) 부호 없는 차례로 줄 세운다.
package org.domi.furnace.server.item;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32C;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.util.HashOps")
public final class HashOps {
    private HashOps() {}

    private static final int MAP_START = 2, MAP_END = 3, LIST_START = 4, LIST_END = 5, BYTE = 6, SHORT = 7, INT = 8, LONG = 9, FLOAT = 10, DOUBLE = 11,
            STRING = 12, BOOLEAN = 13, BYTES_START = 14, BYTES_END = 15, INTS_START = 16, INTS_END = 17, LONGS_START = 18, LONGS_END = 19;

    /** 정규 값(또는 NBT 값)의 해시. */
    public static int hash(Object v) {
        Out o = new Out();
        switch (v) {
            case Boolean b -> o.put(BOOLEAN).put(b ? 1 : 0);
            case Byte b -> o.put(BYTE).put(b);
            case Short s -> o.put(SHORT).le(s, 2);
            case Integer i -> o.put(INT).le(i, 4);
            case Long l -> o.put(LONG).le(l, 8);
            case Float f -> o.put(FLOAT).le(Float.floatToRawIntBits(f), 4);
            case Number n -> o.put(DOUBLE).le(Double.doubleToRawLongBits(n.doubleValue()), 8);
            case String s -> {
                o.put(STRING).le(s.length(), 4);
                for (int i = 0; i < s.length(); i++) o.le(s.charAt(i), 2);
            }
            case byte[] a -> {
                o.put(BYTES_START);
                o.write(a, 0, a.length);
                o.put(BYTES_END);
            }
            case int[] a -> {
                o.put(INTS_START);
                for (int x : a) o.le(x, 4);
                o.put(INTS_END);
            }
            case long[] a -> {
                o.put(LONGS_START);
                for (long x : a) o.le(x, 8);
                o.put(LONGS_END);
            }
            case NbtCompound c -> map(o, c.tags());
            case Map<?, ?> m -> {
                String key = DataComponents.keyOnly(m);
                if (key != null) return hash(key);   // 이름만 있는 참조는 저장 코덱이 글자로 쓴다
                map(o, m);
            }
            case NbtList l -> list(o, l.items());
            case List<?> l -> list(o, l);
            default -> throw new CodecException("Unsupported component value: " + v.getClass().getName());
        }
        return o.crc();
    }

    private static void list(Out o, List<?> l) {
        o.put(LIST_START);
        for (Object x : l) o.le(hash(x), 4);
        o.put(LIST_END);
    }

    private static void map(Out o, Map<?, ?> m) {
        List<long[]> pairs = new ArrayList<>(m.size());
        for (var e : m.entrySet()) pairs.add(new long[] {hash(e.getKey()) & 0xFFFFFFFFL, hash(e.getValue()) & 0xFFFFFFFFL});
        pairs.sort((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        o.put(MAP_START);
        for (long[] p : pairs) o.le(p[0], 4).le(p[1], 4);
        o.put(MAP_END);
    }

    /** 작은 끝 먼저 쓰는 바이트 통(Guava Hasher 의 putInt·putChar 차례). */
    private static final class Out extends ByteArrayOutputStream {
        Out put(int b) { super.write(b); return this; }

        Out le(long v, int bytes) {
            for (int i = 0; i < bytes; i++) super.write((int) (v >>> (8 * i)) & 0xFF);
            return this;
        }

        int crc() {
            CRC32C c = new CRC32C();
            c.update(buf, 0, count);
            return (int) c.getValue();
        }
    }
}
