package net.minecraft.nbt;

import java.util.Arrays;
import java.util.List;

/** long 배열 태그(가변). 원소는 LongTag 로 보인다. */
public final class LongArrayTag extends CollectionTag<LongTag> {

    /** 바닐라 {@code LongArrayTag.TYPE}: 이 클래스 안의 익명 종류(이름·표시 이름·isValue 는 바닐라 1.20.1 jar 와 대조). */
    public static final TagType<LongArrayTag> TYPE = new TagType<>() {
        @Override public String getName() { return "LONG[]"; }
        @Override public String getPrettyName() { return "TAG_Long_Array"; }
    };

    private long[] data;

    public LongArrayTag(long[] data) { this.data = data; }

    public LongArrayTag(List<? extends Number> values) {
        this.data = new long[values.size()];
        for (int i = 0; i < data.length; i++) data[i] = values.get(i).longValue();
    }

    @Override
    public byte getId() { return TAG_LONG_ARRAY; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() {
        return 24 + 8 * data.length;
    }

    @Override
    public byte getElementType() { return TAG_LONG; }

    public long[] getAsLongArray() { return data; }

    @Override
    public LongArrayTag copy() { return new LongArrayTag(Arrays.copyOf(data, data.length)); }

    @Override
    public int size() { return data.length; }

    @Override
    public LongTag get(int i) { return LongTag.valueOf(data[i]); }

    @Override
    public LongTag set(int i, LongTag tag) {
        long old = data[i];
        data[i] = tag.getAsLong();
        touched(null);
        return LongTag.valueOf(old);
    }

    @Override
    public void add(int i, LongTag tag) {
        // 바닐라(ArrayUtils.add)처럼 범위 밖은 IndexOutOfBoundsException(배열 판이 아니라) — T-235 차분 시험
        if (i < 0 || i > data.length) throw new IndexOutOfBoundsException("Index: " + i + ", Length: " + data.length);
        long[] n = Arrays.copyOf(data, data.length + 1);
        System.arraycopy(data, i, n, i + 1, data.length - i);
        n[i] = tag.getAsLong();
        data = n;
        touched(null);
    }

    @Override
    public boolean setTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            data[i] = n.getAsLong();
            touched(null);
            return true;
        }
        return false;
    }

    @Override
    public boolean addTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            add(i, LongTag.valueOf(n.getAsLong()));
            return true;
        }
        return false;
    }

    @Override
    public LongTag remove(int i) {
        long old = data[i];
        long[] n = new long[data.length - 1];
        System.arraycopy(data, 0, n, 0, i);
        System.arraycopy(data, i + 1, n, i, data.length - i - 1);
        data = n;
        touched(null);
        return LongTag.valueOf(old);
    }

    @Override
    public void clear() {
        data = new long[0];
        touched(null);
    }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof LongArrayTag t && Arrays.equals(data, t.data); }

    @Override
    public int hashCode() { return Arrays.hashCode(data); }
}
