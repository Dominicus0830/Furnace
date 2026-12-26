package org.domi.furnace.compat.nms;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.gameevent.vibrations.VibrationInfo;
import net.minecraft.world.level.gameevent.vibrations.VibrationSelector;
import org.domi.furnace.api.nbt.NbtCompound;

/** 진동의 Paper 코덱 변환(2026-12-22). DataFixerUpper 타입을 직접 쓰므로 {@link NmsBlockEntityParts} 에서 떼어 놓았다. */
final class NmsVibrationCodecs {

    private NmsVibrationCodecs() {}

    private static <T> T parse(Codec<T> codec, NbtCompound saved) {
        return NmsDfuResults.orThrow(codec.parse(NbtOps.INSTANCE, (Tag) CompoundTag.fromFurnace(saved)), m -> new IllegalStateException("server value does not parse: " + m + " in " + saved));
    }

    private static <T> NbtCompound encode(Codec<T> codec, T v) {
        return ((CompoundTag) NmsDfuResults.orThrow(codec.encodeStart(NbtOps.INSTANCE, v), m -> new IllegalArgumentException(v + " does not encode: " + m))).furnace();
    }

    static VibrationInfo vibration(NbtCompound saved) { return parse(VibrationInfo.CODEC, saved); }

    static NbtCompound vibration(VibrationInfo v) { return encode(VibrationInfo.CODEC, v); }

    static NbtCompound selector(VibrationSelector v) { return encode(VibrationSelector.CODEC, v); }
}
