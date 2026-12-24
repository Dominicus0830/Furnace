// SPDX-License-Identifier: GPL-3.0-only
// DataConverter 의 NBT 다리를 Furnace 의 NbtCompound·NbtList 위에 다시 쓴 것(원본: PaperMC/DataConverter types/nbt, GPL-3.0).
// 원본은 바닐라 CompoundTag·ListTag 를 감싼다. 숫자 바꿈·종류 규칙은 바닐라와 같게 맞춘다.
package ca.spottedleaf.dataconverter.types.nbt;

import ca.spottedleaf.dataconverter.types.ListType;
import ca.spottedleaf.dataconverter.types.MapType;
import ca.spottedleaf.dataconverter.types.ObjectType;
import ca.spottedleaf.dataconverter.types.TypeUtil;
import ca.spottedleaf.dataconverter.types.Types;

import java.util.Set;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtTags;

public final class NBTMapType implements MapType<String> {

    private final NbtCompound map;

    public NBTMapType() {
        this.map = new NbtCompound();
    }

    public NBTMapType(final NbtCompound tag) {
        this.map = tag;
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || obj.getClass() != NBTMapType.class) {
            return false;
        }

        return NbtTags.equal(this.map, ((NBTMapType)obj).map);
    }

    @Override
    public TypeUtil getTypeUtil() {
        return Types.NBT;
    }

    @Override
    public int hashCode() {
        return NBTListType.hash(this.map);
    }

    @Override
    public String toString() {
        return "NBTMapType{" +
                "map=" + Snbt.write(this.map) +
                '}';
    }

    @Override
    public int size() {
        return this.map.tags().size();
    }

    @Override
    public boolean isEmpty() {
        return this.map.tags().isEmpty();
    }

    @Override
    public void clear() {
        this.map.tags().clear();
    }

    @Override
    public Set<String> keys() {
        return this.map.tags().keySet();
    }

    public NbtCompound getTag() {
        return this.map;
    }

    @Override
    public MapType<String> copy() {
        return new NBTMapType(this.map.copy());
    }

    @Override
    public boolean hasKey(final String key) {
        return this.map.tags().get(key) != null;
    }

    @Override
    public boolean hasKey(final String key, final ObjectType type) {
        final Object tag = this.map.tags().get(key);
        if (tag == null) {
            return false;
        }

        final ObjectType valueType = NBTListType.getType(NbtTags.typeOf(tag));

        return valueType == type || (type == ObjectType.NUMBER && valueType.isNumber());
    }

    @Override
    public void remove(final String key) {
        this.map.tags().remove(key);
    }

    @Override
    public Object getGeneric(final String key) {
        final Object tag = this.map.tags().get(key);
        if (tag == null) {
            return null;
        }

        return NBTListType.wrap(tag);
    }

    @Override
    public Number getNumber(final String key) {
        return this.getNumber(key, null);
    }

    @Override
    public Number getNumber(final String key, final Number dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return n;
        }
        return dfl;
    }

    @Override
    public boolean getBoolean(final String key) {
        return this.getByte(key) != 0;
    }

    @Override
    public boolean getBoolean(final String key, final boolean dfl) {
        return this.getByte(key, dfl ? (byte)1 : (byte)0) != 0;
    }

    @Override
    public void setBoolean(final String key, final boolean val) {
        this.setByte(key, val ? (byte)1 : (byte)0);
    }

    @Override
    public byte getByte(final String key) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NbtTags.asByte(n);
        }
        return 0;
    }

    @Override
    public byte getByte(final String key, final byte dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NbtTags.asByte(n);
        }
        return dfl;
    }

    @Override
    public void setByte(final String key, final byte val) {
        this.map.putByte(key, val);
    }

    @Override
    public short getShort(final String key) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NBTListType.asShort(n);
        }
        return 0;
    }

    @Override
    public short getShort(final String key, final short dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NBTListType.asShort(n);
        }
        return dfl;
    }

    @Override
    public void setShort(final String key, final short val) {
        this.map.putShort(key, val);
    }

    @Override
    public int getInt(final String key) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NbtTags.asInt(n);
        }
        return 0;
    }

    @Override
    public int getInt(final String key, final int dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NbtTags.asInt(n);
        }
        return dfl;
    }

    @Override
    public void setInt(final String key, final int val) {
        this.map.putInt(key, val);
    }

    @Override
    public long getLong(final String key) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NbtTags.asLong(n);
        }
        return 0;
    }

    @Override
    public long getLong(final String key, final long dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return NbtTags.asLong(n);
        }
        return dfl;
    }

    @Override
    public void setLong(final String key, final long val) {
        this.map.putLong(key, val);
    }

    @Override
    public float getFloat(final String key) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return n.floatValue();
        }
        return 0;
    }

    @Override
    public float getFloat(final String key, final float dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return n.floatValue();
        }
        return dfl;
    }

    @Override
    public void setFloat(final String key, final float val) {
        this.map.putFloat(key, val);
    }

    @Override
    public double getDouble(final String key) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return n.doubleValue();
        }
        return 0;
    }

    @Override
    public double getDouble(final String key, final double dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof Number n) {
            return n.doubleValue();
        }
        return dfl;
    }

    @Override
    public void setDouble(final String key, final double val) {
        this.map.putDouble(key, val);
    }

    @Override
    public byte[] getBytes(final String key) {
        return this.getBytes(key, null);
    }

    @Override
    public byte[] getBytes(final String key, final byte[] dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof byte[] a) {
            return a;
        }
        return dfl;
    }

    @Override
    public void setBytes(final String key, final byte[] val) {
        this.map.putByteArray(key, val);
    }

    @Override
    public short[] getShorts(final String key) {
        return this.getShorts(key, null);
    }

    @Override
    public short[] getShorts(final String key, final short[] dfl) {
        // NBT does not support short array
        return dfl;
    }

    @Override
    public void setShorts(final String key, final short[] val) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int[] getInts(final String key) {
        return this.getInts(key, null);
    }

    @Override
    public int[] getInts(final String key, final int[] dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof int[] a) {
            return a;
        }
        return dfl;
    }

    @Override
    public void setInts(final String key, final int[] val) {
        this.map.putIntArray(key, val);
    }

    @Override
    public long[] getLongs(final String key) {
        return this.getLongs(key, null);
    }

    @Override
    public long[] getLongs(final String key, final long[] dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof long[] a) {
            return a;
        }
        return dfl;
    }

    @Override
    public void setLongs(final String key, final long[] val) {
        this.map.putLongArray(key, val);
    }

    @Override
    public ListType getListUnchecked(final String key) {
        return this.getListUnchecked(key, null);
    }

    @Override
    public ListType getListUnchecked(final String key, final ListType dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof NbtList) {
            return new NBTListType((NbtList)tag);
        }
        return dfl;
    }

    @Override
    public void setList(final String key, final ListType val) {
        this.map.put(key, ((NBTListType)val).getTag());
    }

    @Override
    public MapType<String> getMap(final String key) {
        return this.getMap(key, null);
    }

    @Override
    public MapType<String> getMap(final String key, final MapType dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof NbtCompound) {
            return new NBTMapType((NbtCompound)tag);
        }
        return dfl;
    }

    @Override
    public void setMap(final String key, final MapType<?> val) {
        this.map.put(key, ((NBTMapType)val).getTag());
    }

    @Override
    public String getString(final String key) {
        return this.getString(key, null);
    }

    @Override
    public String getString(final String key, final String dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag instanceof String s) {
            return s;
        }
        return dfl;
    }

    @Override
    public String getForcedString(final String key) {
        return this.getForcedString(key, null);
    }

    @Override
    public String getForcedString(final String key, final String dfl) {
        final Object tag = this.map.tags().get(key);
        if (tag != null) {
            return tag instanceof String s ? s : Snbt.write(tag);
        }
        return dfl;
    }

    @Override
    public void setString(final String key, final String val) {
        this.map.putString(key, val);
    }
}
