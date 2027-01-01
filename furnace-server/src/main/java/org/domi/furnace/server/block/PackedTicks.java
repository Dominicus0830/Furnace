// 기다리기만 하는 예약 틱을 접어 두는 꼴(BlockTicks.Container.pack). 예약마다 앞 예약과의 차이만 적어 3~6바이트다(객체·큐·집합으로는 약 80바이트).
package org.domi.furnace.server.block;

import java.util.Arrays;
import java.util.Collection;

final class PackedTicks {

    private PackedTicks() {}

    interface Sink {
        void tick(long pos, int type, long trigger, int priority, long sub);
    }

    /** 앞 예약과 같다는 표시(순번은 앞 + 1). 아니면 차이를 이어 적는다. */
    private static final int TYPE = 1, TRIGGER = 2, PRIORITY = 4, SUB = 8;

    /** Pos.asLong 의 청크 안 자리: y 12비트 | z 4비트 | x 4비트(38번째부터). */
    private static final long X_LOW = 15L << 38;

    /** 모두 한 청크의 예약이어야 한다. 순회 순서를 지킨다. */
    static byte[] write(Collection<BlockTicks.Tick> ticks) {
        byte[] out = new byte[16 + ticks.size() * 6];
        int at = 0, cell = 0, type = 0, priority = 0;
        long trigger = 0, sub = 0;
        for (BlockTicks.Tick t : ticks) {
            if (at + 40 > out.length) out = Arrays.copyOf(out, out.length * 2 + 40);   // 예약 하나는 많아야 1 + 5 + 5 + 10 + 5 + 10
            int same = (t.type == type ? TYPE : 0) | (t.trigger == trigger ? TRIGGER : 0) | (t.priority == priority ? PRIORITY : 0) | (t.sub == sub + 1 ? SUB : 0);
            out[at++] = (byte) same;
            int c = (int) (t.pos & 0xFFFF | (t.pos & X_LOW) >>> 22);
            at = put(out, at, c - cell);
            if ((same & TYPE) == 0) at = put(out, at, (long) t.type - type);
            if ((same & TRIGGER) == 0) at = put(out, at, t.trigger - trigger);
            if ((same & PRIORITY) == 0) at = put(out, at, (long) t.priority - priority);
            if ((same & SUB) == 0) at = put(out, at, t.sub - sub);
            cell = c;
            type = t.type;
            trigger = t.trigger;
            priority = t.priority;
            sub = t.sub;
        }
        return Arrays.copyOf(out, at);
    }

    static void read(byte[] in, int count, long shift, long chunkKey, Sink sink) {
        long base = new Pos((int) (chunkKey >> 32) << 4, 0, (int) chunkKey << 4).asLong();
        int[] at = {0};
        int cell = 0, type = 0, priority = 0;
        long trigger = 0, sub = 0;
        for (int i = 0; i < count; i++) {
            int same = in[at[0]++];
            cell += (int) get(in, at);
            if ((same & TYPE) == 0) type += (int) get(in, at);
            if ((same & TRIGGER) == 0) trigger += get(in, at);
            if ((same & PRIORITY) == 0) priority += (int) get(in, at);
            sub += (same & SUB) == 0 ? get(in, at) : 1;
            sink.tick(base | cell & 0xFFFF | (cell & 0xF0000L) << 22, type, trigger + shift, priority, sub);
        }
    }

    private static int put(byte[] out, int at, long v) {
        long z = v << 1 ^ v >> 63;
        for (; (z & ~0x7FL) != 0; z >>>= 7) out[at++] = (byte) (z | 0x80);
        out[at++] = (byte) z;
        return at;
    }

    private static long get(byte[] in, int[] at) {
        long z = 0;
        for (int shift = 0; ; shift += 7) {
            byte b = in[at[0]++];
            z |= (b & 0x7FL) << shift;
            if (b >= 0) return z >>> 1 ^ -(z & 1);
        }
    }
}
