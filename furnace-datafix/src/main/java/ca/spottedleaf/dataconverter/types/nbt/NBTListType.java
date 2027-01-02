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

    final NbtList list;

    public NBTListType() {
        this.list = new NbtList(NbtIo.TAG_END);
    }

    public NBTListType(final NbtList tag) {
        this.list = tag;
    }

    @Override
    public TypeUtil<Object> getTypeUtil() {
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

    static ObjectType getType(final byte id) {
        switch (id) {
            case NbtIo.TAG_END:
                return ObjectType.NONE;
            case NbtIo.TAG_BYTE:
                return ObjectType.BYTE;
            case NbtIo.TAG_SHORT:
                return ObjectType.SHORT;
            case NbtIo.TAG_INT:
                return ObjectType.INT;
            case NbtIo.TAG_LONG:
                return ObjectType.LONG;
            case NbtIo.TAG_FLOAT:
                return ObjectType.FLOAT;
            case NbtIo.TAG_DOUBLE:
                return ObjectType.DOUBLE;
            case NbtIo.TAG_BYTE_ARRAY:
                return ObjectType.BYTE_ARRAY;
            case NbtIo.TAG_STRING:
                return ObjectType.STRING;
            case NbtIo.TAG_LIST:
                return ObjectType.LIST;
            case NbtIo.TAG_COMPOUND:
                return ObjectType.MAP;
            case NbtIo.TAG_INT_ARRAY:
                return ObjectType.INT_ARRAY;
            case NbtIo.TAG_LONG_ARRAY:
                return ObjectType.LONG_ARRAY;
            default:
                throw new IllegalStateException("Unknown type: " + id);
        }
    }

    @Override
    public ObjectType getUniformType() {
        ObjectType curr = null;

        for (int i = 0, len = this.list.size(); i < len; ++i) {
            final ObjectType tagType = getType(NbtTags.typeOf(this.tag(i)));
            if (curr == null) {
                curr = tagType;
            } else if (tagType != curr) {
                return ObjectType.MIXED;
            }
        }

        return curr == null ? ObjectType.NONE : curr;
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
    public Object getGeneric(final int index) {
        return Types.NBT.baseToGeneric(this.tag(index));
    }

    @Override
    public Number getNumber(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            throw new IllegalStateException();
        }
        return numericTag;
    }

    @Override
    public Number getNumber(final int index, final Number dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            return dfl;
        }
        return numericTag;
    }

    @Override
    public byte getByte(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            throw new IllegalStateException();
        }
        return NbtTags.asByte(numericTag);
    }

    @Override
    public byte getByte(final int index, final byte dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            return dfl;
        }
        return NbtTags.asByte(numericTag);
    }

    @Override
    public void setByte(final int index, final byte to) {
        this.set(index, to);
    }

    @Override
    public short getShort(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            throw new IllegalStateException();
        }
        return asShort(numericTag);
    }

    @Override
    public short getShort(final int index, final short dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            return dfl;
        }
        return asShort(numericTag);
    }

    @Override
    public void setShort(final int index, final short to) {
        this.set(index, to);
    }

    @Override
    public int getInt(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            throw new IllegalStateException();
        }
        return NbtTags.asInt(numericTag);
    }

    @Override
    public int getInt(final int index, final int dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            return dfl;
        }
        return NbtTags.asInt(numericTag);
    }

    @Override
    public void setInt(final int index, final int to) {
        this.set(index, to);
    }

    @Override
    public long getLong(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            throw new IllegalStateException();
        }
        return NbtTags.asLong(numericTag);
    }

    @Override
    public long getLong(final int index, final long dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            return dfl;
        }
        return NbtTags.asLong(numericTag);
    }

    @Override
    public void setLong(final int index, final long to) {
        this.set(index, to);
    }

    @Override
    public float getFloat(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            throw new IllegalStateException();
        }
        return numericTag.floatValue();
    }

    @Override
    public float getFloat(final int index, final float dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            return dfl;
        }
        return numericTag.floatValue();
    }

    @Override
    public void setFloat(final int index, final float to) {
        this.set(index, to);
    }

    @Override
    public double getDouble(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            throw new IllegalStateException();
        }
        return numericTag.doubleValue();
    }

    @Override
    public double getDouble(final int index, final double dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof Number numericTag)) {
            return dfl;
        }
        return numericTag.doubleValue();
    }

    @Override
    public void setDouble(final int index, final double to) {
        this.set(index, to);
    }

    @Override
    public byte[] getBytes(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof byte[] bytes)) {
            throw new IllegalStateException();
        }
        return bytes;
    }


    @Override
    public byte[] getBytes(final int index, final byte[] dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof byte[] bytes)) {
            return dfl;
        }
        return bytes;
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
    public short[] getShorts(final int index, final short[] dfl) {
        // NBT does not support shorts
        throw new UnsupportedOperationException();
    }

    @Override
    public void setShorts(final int index, final short[] to) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int[] getInts(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof int[] ints)) {
            throw new IllegalStateException();
        }
        return ints;
    }

    @Override
    public int[] getInts(final int index, final int[] dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof int[] ints)) {
            return dfl;
        }
        return ints;
    }

    @Override
    public void setInts(final int index, final int[] to) {
        this.set(index, to);
    }

    @Override
    public long[] getLongs(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof long[] longs)) {
            throw new IllegalStateException();
        }
        return longs;
    }

    @Override
    public long[] getLongs(final int index, final long[] dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof long[] longs)) {
            return dfl;
        }
        return longs;
    }

    @Override
    public void setLongs(final int index, final long[] to) {
        this.set(index, to);
    }

    @Override
    public ListType getList(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof NbtList list)) {
            throw new IllegalStateException();
        }
        return new NBTListType(list);
    }

    @Override
    public ListType getList(final int index, final ListType dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof NbtList list)) {
            return dfl;
        }
        return new NBTListType(list);
    }

    @Override
    public void setList(final int index, final ListType list) {
        this.set(index, ((NBTListType)list).getTag());
    }

    @Override
    public MapType getMap(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof NbtCompound compoundTag)) {
            throw new IllegalStateException();
        }
        return new NBTMapType(compoundTag);
    }

    @Override
    public MapType getMap(final int index, final MapType dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof NbtCompound compoundTag)) {
            return dfl;
        }
        return new NBTMapType(compoundTag);
    }

    @Override
    public void setMap(final int index, final MapType to) {
        this.set(index, ((NBTMapType)to).getTag());
    }

    @Override
    public String getString(final int index) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof String stringTag)) {
            throw new IllegalStateException();
        }
        return stringTag;
    }


    @Override
    public String getString(final int index, final String dfl) {
        final Object tag = this.tag(index); // does bound checking for us
        if (!(tag instanceof String stringTag)) {
            return dfl;
        }
        return stringTag;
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
    public void addMap(final MapType map) {
        this.add(((NBTMapType)map).getTag());
    }

    @Override
    public void addMap(final int index, final MapType map) {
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

    // ---- 1.21.5 부터의 ListTag: 종류가 섞일 수 있다. NbtList 는 한 종류만 담으므로 섞이면 저장 꼴(모두 컴파운드, 컴파운드가 아닌 것은 {"": 값})로 바꿔 담는다.

    private Object tag(final int index) {
        return unwrap(this.list.get(index));
    }

    static Object unwrap(final Object tag) {
        if (tag instanceof NbtCompound c && c.tags().size() == 1) {
            final Object inner = c.tags().get("");
            if (inner != null) {
                return inner;
            }
        }
        return tag;
    }

    /** 섞인 목록에 담는 꼴: 컴파운드가 아닌 것과 포장처럼 보이는 컴파운드는 {"": 값}. */
    private static NbtCompound wrapper(final Object value) {
        if (value instanceof NbtCompound c && !(c.tags().size() == 1 && c.tags().containsKey(""))) {
            return c;
        }
        final NbtCompound ret = new NbtCompound();
        ret.put("", value);
        return ret;
    }

    private void mix() {
        if (this.list.elementType() == NbtIo.TAG_COMPOUND) {
            return;
        }
        final Object[] old = this.list.items().toArray();
        this.list.clear();
        for (final Object o : old) {
            this.list.addTag(this.list.size(), wrapper(o), NbtIo.TAG_COMPOUND);
        }
    }

    private boolean fits(final Object value) {
        return this.list.size() == 0 || this.list.elementType() == NbtTags.typeOf(value)
                && !(value instanceof NbtCompound c && c.tags().size() == 1 && c.tags().containsKey(""));
    }

    private void set(final int index, final Object value) {
        if (this.list.elementType() != NbtTags.typeOf(value) || !this.fits(value)) {
            this.mix();
            this.list.setTag(index, wrapper(value), NbtIo.TAG_COMPOUND);
            return;
        }
        this.list.setTag(index, value, NbtTags.typeOf(value));
    }

    private void add(final Object value) {
        this.add(this.list.size(), value);
    }

    private void add(final int index, final Object value) {
        if (!this.fits(value)) {
            this.mix();
            this.list.addTag(index, wrapper(value), NbtIo.TAG_COMPOUND);
            return;
        }
        this.list.addTag(index, value, NbtTags.typeOf(value));
    }

    static short asShort(final Number n) {
        return n instanceof Float || n instanceof Double ? (short)(NbtTags.asInt(n) & 0xFFFF) : n.shortValue();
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
