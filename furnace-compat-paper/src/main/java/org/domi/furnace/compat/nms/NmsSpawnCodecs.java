package org.domi.furnace.compat.nms;

import java.util.Optional;

/**
 * 스포너 스폰 데이터의 Paper 코덱 변환. DataFixerUpper 타입(DynamicOps)을 직접 쓰므로 {@link NmsLinkedSpawner} 에서 떼어 놓았다 —
 * 라이브러리 없이 링크되는 클래스에 DFU 참조가 섞이지 않게 한다(스포너를 실제로 부를 때만 올라간다).
 */
final class NmsSpawnCodecs {
    private NmsSpawnCodecs() {}

    static Optional<net.minecraft.world.level.SpawnData> parseData(net.minecraft.nbt.Tag tag) {
        return net.minecraft.world.level.SpawnData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result();
    }

    static Optional<net.minecraft.nbt.Tag> encodeData(net.minecraft.world.level.SpawnData data) {
        return net.minecraft.world.level.SpawnData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).result();
    }

    static Optional<net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData>> parseList(net.minecraft.nbt.Tag tag) {
        return net.minecraft.world.level.SpawnData.LIST_CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result();
    }

    static Optional<net.minecraft.nbt.Tag> encodeList(net.minecraft.util.random.SimpleWeightedRandomList<net.minecraft.world.level.SpawnData> list) {
        return net.minecraft.world.level.SpawnData.LIST_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, list).result();
    }
}
