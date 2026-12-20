package org.domi.furnace.compat.nms;

import java.util.Optional;

/**
 * 벌집 벌(Occupant)의 Paper 코덱 변환(2026-12-20). DataFixerUpper 타입(DynamicOps)을 직접 쓰므로 {@link NmsBeehive} 에서 떼어 놓았다
 * ({@link NmsSpawnCodecs} 와 같은 까닭). Occupant 는 레코드라 Object 로 주고받는다.
 */
final class NmsBeeCodecs {
    private NmsBeeCodecs() {}

    static Optional<Object> parseOccupant(net.minecraft.nbt.Tag tag) {
        return net.minecraft.world.level.block.entity.BeehiveBlockEntity.Occupant.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result().map(o -> (Object) o);
    }

    static Optional<net.minecraft.nbt.Tag> encodeOccupant(Object occupant) {
        return net.minecraft.world.level.block.entity.BeehiveBlockEntity.Occupant.CODEC
                .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, (net.minecraft.world.level.block.entity.BeehiveBlockEntity.Occupant) occupant).result();
    }
}
