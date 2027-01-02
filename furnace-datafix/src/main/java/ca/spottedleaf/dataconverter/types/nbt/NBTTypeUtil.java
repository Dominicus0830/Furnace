// SPDX-License-Identifier: GPL-3.0-only
// DataConverter 의 NBT 다리를 Furnace 의 NbtCompound·NbtList 위에 다시 쓴 것(원본: PaperMC/DataConverter types/nbt, GPL-3.0).
// 원본은 바닐라 CompoundTag·ListTag 를 감싼다. 숫자 바꿈·종류 규칙은 바닐라와 같게 맞춘다.
package ca.spottedleaf.dataconverter.types.nbt;

import ca.spottedleaf.dataconverter.minecraft.converters.helpers.CopyHelper;
import ca.spottedleaf.dataconverter.types.ListType;
import ca.spottedleaf.dataconverter.types.MapType;
import ca.spottedleaf.dataconverter.types.TypeUtil;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;

public final class NBTTypeUtil implements TypeUtil<Object> {

    @Override
    public ListType createEmptyList() {
        return new NBTListType();
    }

    @Override
    public MapType createEmptyMap() {
        return new NBTMapType();
    }

    @Override
    public Object convertTo(final Object valueGeneric, final TypeUtil<?> to) {
        if (valueGeneric == null || valueGeneric instanceof String || valueGeneric instanceof Boolean) {
            return valueGeneric;
        }
        if (valueGeneric instanceof Number number) {
            if (CopyHelper.sanitizeNumber(number) == null) {
                throw new IllegalStateException("Unknown type: " + number);
            }
            return number;
        }
        if (valueGeneric instanceof NBTListType listType) {
            return convertNBT(to, listType.list);
        }
        if (valueGeneric instanceof NBTMapType mapType) {
            return convertNBT(to, mapType.map);
        }
        throw new IllegalStateException("Unknown type: " + valueGeneric);
    }

    @Override
    public Object convertFromBaseToGeneric(final Object input, final TypeUtil<?> to) {
        return convertNBTToGeneric(to, input);
    }

    // NBT 값 = Furnace 의 NbtCompound·NbtList·String·배열·Number. 목록 원소의 {"": 값} 포장은 NBTListType 이 벗긴다.
    @Override
    public Object baseToGeneric(final Object input) {
        return switch (input) {
            case null -> null;
            case NbtCompound ct -> new NBTMapType(ct);
            case NbtList lt -> new NBTListType(lt);
            case String st -> st;
            case byte[] bt -> bt;
            case int[] it -> it;
            case long[] lt -> lt;
            case Number nt -> nt;
            default -> throw new IllegalStateException("Unknown tag: " + input);
        };
    }

    @Override
    public Object genericToBase(final Object input) {
        return switch (input) {
            case null -> null;
            case NBTMapType mapType -> mapType.map;
            case NBTListType listType -> listType.list;
            case String string -> string;
            case Boolean bool -> (byte)(bool.booleanValue() ? 1 : 0);
            case Byte b -> b;
            case Short s -> s;
            case Integer i -> i;
            case Long l -> l;
            case byte[] bytes -> bytes;
            case int[] ints -> ints;
            case long[] longs -> longs;

            default -> throw new IllegalStateException("Unrecognized type " + input);
        };
    }

    private static Object convertNBTToGeneric(final TypeUtil<?> to, final Object nbt) {
        return switch (nbt) {
            case null -> null;
            case NbtCompound ct -> convertNBT(to, ct);
            case NbtList lt -> convertNBT(to, lt);
            case String st -> st;
            case byte[] bt -> bt;
            case int[] it -> it;
            case long[] lt -> lt;
            case Number nt -> nt;
            default -> throw new IllegalStateException("Unknown tag: " + nbt);
        };
    }

    public static MapType convertNBT(final TypeUtil<?> to, final NbtCompound nbt) {
        final MapType ret = to.createEmptyMap();

        for (final String key : nbt.tags().keySet()) {
            ret.setGeneric(key, convertNBTToGeneric(to, nbt.tags().get(key)));
        }

        return ret;
    }

    public static ListType convertNBT(final TypeUtil<?> to, final NbtList nbt) {
        final ListType ret = to.createEmptyList();

        for (int i = 0, len = nbt.size(); i < len; ++i) {
            ret.addGeneric(convertNBTToGeneric(to, NBTListType.unwrap(nbt.get(i))));
        }

        return ret;
    }
}
