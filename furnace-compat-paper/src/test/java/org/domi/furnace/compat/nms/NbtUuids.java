package org.domi.furnace.compat.nms;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** 시험 도우미: 1.21.5 부터 태그에 {@code putUUID}·{@code getUUID} 가 없어 정수 4개 배열(바닐라 UUIDUtil.CODEC 저장 모양)로 읽고 쓴다. */
public final class NbtUuids {
    private NbtUuids() {}

    public static int[] ints(UUID id) {
        long most = id.getMostSignificantBits(), least = id.getLeastSignificantBits();
        return new int[] {(int) (most >> 32), (int) most, (int) (least >> 32), (int) least};
    }

    public static UUID get(CompoundTag tag, String key) {
        int[] v = tag.getIntArray(key).orElseThrow();
        return new UUID((long) v[0] << 32 | v[1] & 0xFFFFFFFFL, (long) v[2] << 32 | v[3] & 0xFFFFFFFFL);
    }

    public static void put(CompoundTag tag, String key, UUID id) { tag.putIntArray(key, ints(id)); }
}
