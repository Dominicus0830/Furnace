package net.minecraft.nbt;

import java.util.Arrays;
import java.util.Optional;

/** int 배열 태그(가변). 원소는 IntTag 로 보인다. */
public final class IntArrayTag implements CollectionTag {

    public static final TagType<IntArrayTag> TYPE = new TagType.VariableSize<>() {
        @Override public String getName() { return "INT[]"; }
        @Override public String getPrettyName() { return "TAG_Int_Array"; }
    };

    private int[] data;

    public IntArrayTag(int[] data) { this.data = data; }

    @Override
    public byte getId() { return 11; }

    @Override
    public TagType<IntArrayTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 24 + 4 * data.length; }

    public int[] getAsIntArray() { return data; }

    @Override
    public Optional<int[]> asIntArray() { return Optional.of(data); }

    @Override
    public IntArrayTag copy() { return new IntArrayTag(Arrays.copyOf(data, data.length)); }

    @Override
    public int size() { return data.length; }

    @Override
    public IntTag get(int i) { return IntTag.valueOf(data[i]); }

    @Override
    public boolean setTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            data[i] = n.intValue();
            return true;
        }
        return false;
    }

    @Override
    public boolean addTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            // 바닐라(ArrayUtils.add)처럼 범위 밖은 IndexOutOfBoundsException
            if (i < 0 || i > data.length) throw new IndexOutOfBoundsException("Index: " + i + ", Length: " + data.length);
            int[] out = Arrays.copyOf(data, data.length + 1);
            System.arraycopy(data, i, out, i + 1, data.length - i);
            out[i] = n.intValue();
            data = out;
            return true;
        }
        return false;
    }

    @Override
    public IntTag remove(int i) {
        int old = data[i];
        int[] out = new int[data.length - 1];
        System.arraycopy(data, 0, out, 0, i);
        System.arraycopy(data, i + 1, out, i, data.length - i - 1);
        data = out;
        return IntTag.valueOf(old);
    }

    @Override
    public void clear() { data = new int[0]; }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof IntArrayTag t && Arrays.equals(data, t.data); }

    @Override
    public int hashCode() { return Arrays.hashCode(data); }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
