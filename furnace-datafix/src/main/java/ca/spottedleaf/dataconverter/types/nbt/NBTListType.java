// SPDX-License-Identifier: GPL-3.0-only
// DataConverter 의 NBT 다리를 Furnace 의 NbtCompound·NbtList 위에 다시 쓴 것(원본: PaperMC/DataConverter types/nbt, GPL-3.0).
// 원본은 바닐라 CompoundTag·ListTag 를 감싼다. 숫자 바꿈·종류 규칙은 바닐라와 같게 맞춘다.
package ca.spottedleaf.dataconverter.types.nbt;

import ca.spottedleaf.dataconverter.types.ObjectType;
import ca.spottedleaf.dataconverter.types.ListType;
import ca.spottedleaf.dataconverter.types.MapType;
import ca.spottedleaf.dataconverter.types.TypeUtil;
import ca.spottedleaf.dataconverter.types.Types;
import java.util.Arrays;
import java.util.Map;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtTags;

public final class NBTListType implements ListType {

    private final NbtList list;

    public NBTListType() {
        this.list = new NbtList(NbtIo.TAG_END);
    }

    public NBTListType(final NbtList tag) {
        this.list = tag;
    }

    @Override
    public TypeUtil getTypeUtil() {
        return Types.NBT;
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || obj.getClass() != NBTListType.class) {
            return false;
        }

        return NbtTags.equal(this.list, ((NBTListType)obj).list);
    }

    @Override
    public int hashCode() {
        return hash(this.list);
    }

    @Override
    public String toString() {
        return "NBTListType{" +
                "list=" + Snbt.write(this.list) +
                '}';
    }

    public NbtList getTag() {
        return this.list;
    }

    @Override
    public ListType copy() {
        return new NBTListType(this.list.copy());
    }

    protected static ObjectType getType(final byte id) {
        switch (id) {
            case 0: // END
                return ObjectType.NONE;
            case 1: // BYTE
                return ObjectType.BYTE;
            case 2: // SHORT
                return ObjectType.SHORT;
            case 3: // INT
                return ObjectType.INT;
            case 4: // LONG
                return ObjectType.LONG;
            case 5: // FLOAT
                return ObjectType.FLOAT;
            case 6: // DOUBLE
                return ObjectType.DOUBLE;
            case 7: // BYTE_ARRAY
                return ObjectType.BYTE_ARRAY;
            case 8: // STRING
                return ObjectType.STRING;
            case 9: // LIST
                return ObjectType.LIST;
            case 10: // COMPOUND
                return ObjectType.MAP;
            case 11: // INT_ARRAY
                return ObjectType.INT_ARRAY;
            case 12: // LONG_ARRAY
                return ObjectType.LONG_ARRAY;
            default:
                throw new IllegalStateException("Unknown type: " + id);
        }
    }

    @Override
    public ObjectType getType() {
        return getType(this.list.elementType());
    }

    @Override
    public int size() {
        return this.list.size();
    }

    @Override
    public void remove(final int index) {
        this.list.remove(index);
    }

    @Override
    public Number getNumber(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof Number n)) {
            throw new IllegalStateException();
        }
        return n;
    }

    @Override
    public byte getByte(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof Number n)) {
            throw new IllegalStateException();
        }
        return NbtTags.asByte(n);
    }

    @Override
    public void setByte(final int index, final byte to) {
        this.set(index, to);
    }

    @Override
    public short getShort(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof Number n)) {
            throw new IllegalStateException();
        }
        return asShort(n);
    }

    @Override
    public void setShort(final int index, final short to) {
        this.set(index, to);
    }

    @Override
    public int getInt(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof Number n)) {
            throw new IllegalStateException();
        }
        return NbtTags.asInt(n);
    }

    @Override
    public void setInt(final int index, final int to) {
        this.set(index, to);
    }

    @Override
    public long getLong(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof Number n)) {
            throw new IllegalStateException();
        }
        return NbtTags.asLong(n);
    }

    @Override
    public void setLong(final int index, final long to) {
        this.set(index, to);
    }

    @Override
    public float getFloat(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof Number n)) {
            throw new IllegalStateException();
        }
        return n.floatValue();
    }

    @Override
    public void setFloat(final int index, final float to) {
        this.set(index, to);
    }

    @Override
    public double getDouble(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof Number n)) {
            throw new IllegalStateException();
        }
        return n.doubleValue();
    }

    @Override
    public void setDouble(final int index, final double to) {
        this.set(index, to);
    }

    @Override
    public byte[] getBytes(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof byte[] a)) {
            throw new IllegalStateException();
        }
        return a;
    }

    @Override
    public void setBytes(final int index, final byte[] to) {
        this.set(index, to);
    }

    @Override
    public short[] getShorts(final int index) {
        // NBT does not support shorts
        throw new UnsupportedOperationException();
    }

    @Override
    public void setShorts(final int index, final short[] to) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int[] getInts(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof int[] a)) {
            throw new IllegalStateException();
        }
        return a;
    }

    @Override
    public void setInts(final int index, final int[] to) {
        this.set(index, to);
    }

    @Override
    public long[] getLongs(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof long[] a)) {
            throw new IllegalStateException();
        }
        return a;
    }

    @Override
    public void setLongs(final int index, final long[] to) {
        this.set(index, to);
    }

    @Override
    public ListType getList(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof NbtList)) {
            throw new IllegalStateException();
        }
        return new NBTListType((NbtList)tag);
    }

    @Override
    public void setList(final int index, final ListType list) {
        this.set(index, ((NBTListType)list).getTag());
    }

    @Override
    public MapType<String> getMap(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof NbtCompound)) {
            throw new IllegalStateException();
        }
        return new NBTMapType((NbtCompound)tag);
    }

    @Override
    public void setMap(final int index, final MapType<?> to) {
        this.set(index, ((NBTMapType)to).getTag());
    }

    @Override
    public String getString(final int index) {
        final Object tag = this.list.get(index); // does bound checking for us
        if (!(tag instanceof String s)) {
            throw new IllegalStateException();
        }
        return s;
    }

    @Override
    public void setString(final int index, final String to) {
        this.set(index, to);
    }

    @Override
    public void addByte(final byte b) {
        this.add(b);
    }

    @Override
    public void addByte(final int index, final byte b) {
        this.add(index, b);
    }

    @Override
    public void addShort(final short s) {
        this.add(s);
    }

    @Override
    public void addShort(final int index, final short s) {
        this.add(index, s);
    }

    @Override
    public void addInt(final int i) {
        this.add(i);
    }

    @Override
    public void addInt(final int index, final int i) {
        this.add(index, i);
    }

    @Override
    public void addLong(final long l) {
        this.add(l);
    }

    @Override
    public void addLong(final int index, final long l) {
        this.add(index, l);
    }

    @Override
    public void addFloat(final float f) {
        this.add(f);
    }

    @Override
    public void addFloat(final int index, final float f) {
        this.add(index, f);
    }

    @Override
    public void addDouble(final double d) {
        this.add(d);
    }

    @Override
    public void addDouble(final int index, final double d) {
        this.add(index, d);
    }

    @Override
    public void addByteArray(final byte[] arr) {
        this.add(arr);
    }

    @Override
    public void addByteArray(final int index, final byte[] arr) {
        this.add(index, arr);
    }

    @Override
    public void addShortArray(final short[] arr) {
        // NBT does not support short[]
        throw new UnsupportedOperationException();
    }

    @Override
    public void addShortArray(final int index, final short[] arr) {
        // NBT does not support short[]
        throw new UnsupportedOperationException();
    }

    @Override
    public void addIntArray(final int[] arr) {
        this.add(arr);
    }

    @Override
    public void addIntArray(final int index, final int[] arr) {
        this.add(index, arr);
    }

    @Override
    public void addLongArray(final long[] arr) {
        this.add(arr);
    }

    @Override
    public void addLongArray(final int index, final long[] arr) {
        this.add(index, arr);
    }

    @Override
    public void addList(final ListType list) {
        this.add(((NBTListType)list).getTag());
    }

    @Override
    public void addList(final int index, final ListType list) {
        this.add(index, ((NBTListType)list).getTag());
    }

    @Override
    public void addMap(final MapType<?> map) {
        this.add(((NBTMapType)map).getTag());
    }

    @Override
    public void addMap(final int index, final MapType<?> map) {
        this.add(index, ((NBTMapType)map).getTag());
    }

    @Override
    public void addString(final String string) {
        this.add(string);
    }

    @Override
    public void addString(final int index, final String string) {
        this.add(index, string);
    }

    // ---- 바닐라 ListTag 의 종류 규칙: 종류가 다른 것을 넣으면 거절한다.

    private void set(final int index, final Object value) {
        if (!this.list.setTag(index, value, NbtTags.typeOf(value))) {
            throw mismatch(value);
        }
    }

    private void add(final Object value) {
        this.add(this.list.size(), value);
    }

    private void add(final int index, final Object value) {
        if (!this.list.addTag(index, value, NbtTags.typeOf(value))) {
            throw mismatch(value);
        }
    }

    private UnsupportedOperationException mismatch(final Object value) {
        return new UnsupportedOperationException("Trying to add tag of type " + NbtTags.typeOf(value) + " to list of " + this.list.elementType());
    }

    static short asShort(final Number n) {
        return n instanceof Float || n instanceof Double ? (short)(NbtTags.asInt(n) & 0xFFFF) : n.shortValue();
    }

    /** MapType.getGeneric 이 돌려주는 꼴. */
    static Object wrap(final Object tag) {
        if (tag instanceof NbtCompound c) {
            return new NBTMapType(c);
        }
        if (tag instanceof NbtList l) {
            return new NBTListType(l);
        }
        return tag;
    }

    /** NbtTags.equal 과 맞는 깊은 해시. */
    static int hash(final Object tag) {
        if (tag instanceof NbtCompound c) {
            int h = 0;
            for (final Map.Entry<String, Object> e : c.tags().entrySet()) {
                h += e.getKey().hashCode() ^ hash(e.getValue());
            }
            return h;
        }
        if (tag instanceof NbtList l) {
            int h = 1;
            for (final Object o : l.items()) {
                h = 31 * h + hash(o);
            }
            return h;
        }
        if (tag instanceof byte[] a) {
            return Arrays.hashCode(a);
        }
        if (tag instanceof int[] a) {
            return Arrays.hashCode(a);
        }
        if (tag instanceof long[] a) {
            return Arrays.hashCode(a);
        }
        return tag.hashCode();
    }
}
