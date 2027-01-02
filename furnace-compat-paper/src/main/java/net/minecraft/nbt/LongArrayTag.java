package net.minecraft.nbt;

import java.util.Arrays;
import java.util.Optional;

/** long 배열 태그(가변). 원소는 LongTag 로 보인다. */
public final class LongArrayTag implements CollectionTag {

    public static final TagType<LongArrayTag> TYPE = new TagType.VariableSize<>() {
        @Override public String getName() { return "LONG[]"; }
        @Override public String getPrettyName() { return "TAG_Long_Array"; }
    };

    private long[] data;

    public LongArrayTag(long[] data) { this.data = data; }

    @Override
    public byte getId() { return 12; }

    @Override
    public TagType<LongArrayTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 24 + 8 * data.length; }

    public long[] getAsLongArray() { return data; }

    @Override
    public Optional<long[]> asLongArray() { return Optional.of(data); }

    @Override
    public LongArrayTag copy() { return new LongArrayTag(Arrays.copyOf(data, data.length)); }

    @Override
    public int size() { return data.length; }

    @Override
    public LongTag get(int i) { return LongTag.valueOf(data[i]); }

    @Override
    public boolean setTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            data[i] = n.longValue();
            return true;
        }
        return false;
    }

    @Override
    public boolean addTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            // 바닐라(ArrayUtils.add)처럼 범위 밖은 IndexOutOfBoundsException
            if (i < 0 || i > data.length) throw new IndexOutOfBoundsException("Index: " + i + ", Length: " + data.length);
            long[] out = Arrays.copyOf(data, data.length + 1);
            System.arraycopy(data, i, out, i + 1, data.length - i);
            out[i] = n.longValue();
            data = out;
            return true;
        }
        return false;
    }

    @Override
    public LongTag remove(int i) {
        long old = data[i];
        long[] out = new long[data.length - 1];
        System.arraycopy(data, 0, out, 0, i);
        System.arraycopy(data, i + 1, out, i, data.length - i - 1);
        data = out;
        return LongTag.valueOf(old);
    }

    @Override
    public void clear() { data = new long[0]; }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof LongArrayTag t && Arrays.equals(data, t.data); }

    @Override
    public int hashCode() { return Arrays.hashCode(data); }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
