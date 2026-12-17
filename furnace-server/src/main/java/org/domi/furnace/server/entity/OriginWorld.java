package org.domi.furnace.server.entity;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

/** Paper Entity#getOrigin 의 월드: NBT {@code Paper.OriginWorld}(UUID, 정수 4개). 월드 UID 는 호환 계층 CraftWorld.uidOf 와 같은 식이다. */
public final class OriginWorld {

    private OriginWorld() {}

    /** 차원 키의 월드 UID(호환 계층 CraftWorld.uidOf 와 같은 값). */
    public static UUID uid(String dimension) {
        return dimension == null ? null : UUID.nameUUIDFromBytes(("furnace-world:" + dimension).getBytes(StandardCharsets.UTF_8));
    }

    public static void write(NbtCompound tag, UUID world) {
        if (world == null) return;
        long m = world.getMostSignificantBits(), l = world.getLeastSignificantBits();
        tag.putIntArray("Paper.OriginWorld", new int[] {(int) (m >> 32), (int) m, (int) (l >> 32), (int) l});
    }

    /** 없거나 모양이 틀리면 null(Paper 처럼 지금 월드로 본다). */
    public static UUID read(NbtCompound tag) {
        int[] a = tag.getIntArray("Paper.OriginWorld");
        if (a.length != 4) return null;
        return new UUID((long) a[0] << 32 | (a[1] & 0xFFFFFFFFL), (long) a[2] << 32 | (a[3] & 0xFFFFFFFFL));
    }
}
