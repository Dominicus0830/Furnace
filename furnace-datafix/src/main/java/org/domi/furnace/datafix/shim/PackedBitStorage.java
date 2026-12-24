// SPDX-License-Identifier: GPL-3.0-only
// 1.16 앞의 촘촘한 비트 배열(값이 long 경계를 걸친다) — 바닐라 net.minecraft.util.datafix.PackedBitStorage 자리.
package org.domi.furnace.datafix.shim;

public final class PackedBitStorage {
    private final long[] data;
    private final int bits;
    private final long mask;
    private final int size;

    public PackedBitStorage(int bits, int size) { this(bits, size, new long[(size * bits + 63) / 64]); }

    public PackedBitStorage(int bits, int size, long[] data) {
        if (bits < 1 || bits > 32) throw new IllegalArgumentException("bits " + bits);
        int length = (size * bits + 63) / 64;
        if (data.length != length) throw new IllegalArgumentException("Invalid length given for storage, got: " + data.length + " but expected: " + length);
        this.bits = bits;
        this.size = size;
        this.data = data;
        this.mask = (1L << bits) - 1L;
    }

    public void set(int index, int value) {
        check(index);
        if (value < 0 || value > mask) throw new IllegalArgumentException("value " + value);
        int bit = index * bits;
        int first = bit >> 6;
        int last = (bit + bits - 1) >> 6;
        int shift = bit & 63;
        data[first] = data[first] & ~(mask << shift) | (value & mask) << shift;
        if (first != last) {
            int used = 64 - shift;
            int rest = bits - used;
            data[last] = data[last] >>> rest << rest | (value & mask) >> used;
        }
    }

    public int get(int index) {
        check(index);
        int bit = index * bits;
        int first = bit >> 6;
        int last = (bit + bits - 1) >> 6;
        int shift = bit & 63;
        if (first == last) return (int) (data[first] >>> shift & mask);
        return (int) ((data[first] >>> shift | data[last] << (64 - shift)) & mask);
    }

    private void check(int index) {
        if (index < 0 || index >= size) throw new IndexOutOfBoundsException(index);
    }

    public long[] getRaw() { return data; }

    public int getBits() { return bits; }
}
