package net.minecraft.nbt;

import java.util.Arrays;
import java.util.Optional;

/** byte 배열 태그(가변). 원소는 ByteTag 로 보인다. */
public final class ByteArrayTag implements CollectionTag {

    public static final TagType<ByteArrayTag> TYPE = new TagType.VariableSize<>() {
        @Override public String getName() { return "BYTE[]"; }
        @Override public String getPrettyName() { return "TAG_Byte_Array"; }
    };

    private byte[] data;

    public ByteArrayTag(byte[] data) { this.data = data; }

    @Override
    public byte getId() { return 7; }

    @Override
    public TagType<ByteArrayTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 24 + 1 * data.length; }

    public byte[] getAsByteArray() { return data; }

    @Override
    public Optional<byte[]> asByteArray() { return Optional.of(data); }

    @Override
    public ByteArrayTag copy() { return new ByteArrayTag(Arrays.copyOf(data, data.length)); }

    @Override
    public int size() { return data.length; }

    @Override
    public ByteTag get(int i) { return ByteTag.valueOf(data[i]); }

    @Override
    public boolean setTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            data[i] = n.byteValue();
            return true;
        }
        return false;
    }

    @Override
    public boolean addTag(int i, Tag tag) {
        if (tag instanceof NumericTag n) {
            // 바닐라(ArrayUtils.add)처럼 범위 밖은 IndexOutOfBoundsException
            if (i < 0 || i > data.length) throw new IndexOutOfBoundsException("Index: " + i + ", Length: " + data.length);
            byte[] out = Arrays.copyOf(data, data.length + 1);
            System.arraycopy(data, i, out, i + 1, data.length - i);
            out[i] = n.byteValue();
            data = out;
            return true;
        }
        return false;
    }

    @Override
    public ByteTag remove(int i) {
        byte old = data[i];
        byte[] out = new byte[data.length - 1];
        System.arraycopy(data, 0, out, 0, i);
        System.arraycopy(data, i + 1, out, i, data.length - i - 1);
        data = out;
        return ByteTag.valueOf(old);
    }

    @Override
    public void clear() { data = new byte[0]; }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof ByteArrayTag t && Arrays.equals(data, t.data); }

    @Override
    public int hashCode() { return Arrays.hashCode(data); }

    @Override
    public String toString() { return org.domi.furnace.api.nbt.Snbt.write(NbtBridge.toFurnace(this)); }
}
