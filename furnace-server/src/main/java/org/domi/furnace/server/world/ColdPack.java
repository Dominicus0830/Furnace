// 아무도 만지지 않는 청크의 블록·빛 배열을 압축해 두는 코덱. 메모리가 모자랄 때만 쓴다(Region.freezeColdChunks). 읽는 순간 원래 배열로 풀리므로
// 내용은 언제나 같다. LZ4 원시 블록이라 한 섹션(약 2KB)을 푸는 데 몇 µs 다.
package org.domi.furnace.server.world;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.util.Arrays;
import org.domi.furnace.server.world.anvil.Lz4Block;

public final class ColdPack {

    private ColdPack() {}

    /** 압축해도 이득이 없는 배열의 표시. 바뀔 때까지 다시 해 보지 않는다. */
    static final byte[] INCOMPRESSIBLE = new byte[0];

    private static final VarHandle LONG = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);

    /** 작업 배열(스레드마다 하나) — 메모리가 모자랄 때 도는 일이라 청크마다 새로 잡지 않는다. */
    private static final class Work {
        final int[] table = Lz4Block.newTable();
        byte[] raw = {}, out = {};

        byte[] raw(int n) { return raw.length >= n ? raw : (raw = new byte[n]); }

        byte[] out(int n) { return out.length >= n ? out : (out = new byte[n]); }
    }

    private static final ThreadLocal<Work> WORK = ThreadLocal.withInitial(Work::new);

    /** 4분의 1 넘게 줄지 않으면 {@link #INCOMPRESSIBLE}. */
    static byte[] pack(long[] data) {
        Work w = WORK.get();
        int n = data.length << 3;
        byte[] raw = w.raw(n);
        for (int i = 0; i < data.length; i++) LONG.set(raw, i << 3, data[i]);
        return pack(w, raw, n);
    }

    static long[] unpackLongs(byte[] packed, int longs) {
        int n = longs << 3;
        byte[] raw = WORK.get().raw(n);
        decode(packed, raw, n);
        long[] data = new long[longs];
        for (int i = 0; i < longs; i++) data[i] = (long) LONG.get(raw, i << 3);
        return data;
    }

    public static byte[] pack(byte[] data) { return pack(WORK.get(), data, data.length); }

    public static byte[] unpackBytes(byte[] packed, int length) {
        byte[] out = new byte[length];
        decode(packed, out, length);
        return out;
    }

    /** 줄이지 못했는가. */
    public static boolean incompressible(byte[] packed) { return packed == INCOMPRESSIBLE; }

    private static byte[] pack(Work w, byte[] raw, int n) {
        byte[] out = w.out(Lz4Block.maxLength(n));
        int len = Lz4Block.encodeBlock(raw, 0, n, out, w.table);
        return len > n - (n >> 2) ? INCOMPRESSIBLE : Arrays.copyOf(out, len);
    }

    private static void decode(byte[] packed, byte[] out, int length) {
        try {
            int n = Lz4Block.decodeBlock(packed, 0, packed.length, out);
            if (n != length) throw new IllegalStateException("packed chunk data has " + n + " bytes, expected " + length);
        } catch (IOException e) {
            throw new IllegalStateException("packed chunk data is corrupt", e);
        }
    }
}
