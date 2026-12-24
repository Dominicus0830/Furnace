// SPDX-License-Identifier: GPL-3.0-only
// DataConverter 의 NBT 다리를 Furnace 의 NbtCompound·NbtList 위에 다시 쓴 것(원본: PaperMC/DataConverter types/nbt, GPL-3.0).
// 원본은 바닐라 CompoundTag·ListTag 를 감싼다. 숫자 바꿈·종류 규칙은 바닐라와 같게 맞춘다.
package ca.spottedleaf.dataconverter.types.nbt;

import ca.spottedleaf.dataconverter.types.ListType;
import ca.spottedleaf.dataconverter.types.MapType;
import ca.spottedleaf.dataconverter.types.TypeUtil;

public final class NBTTypeUtil implements TypeUtil {

    @Override
    public ListType createEmptyList() {
        return new NBTListType();
    }

    @Override
    public MapType<String> createEmptyMap() {
        return new NBTMapType();
    }
}
