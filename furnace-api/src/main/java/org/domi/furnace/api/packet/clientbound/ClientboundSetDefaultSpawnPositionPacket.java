// 나침반·지도가 가리키는 기본 스폰 위치와 방향(angle 은 도).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;

public record ClientboundSetDefaultSpawnPositionPacket(BlockPos pos, float angle) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetDefaultSpawnPositionPacket> type() { return PacketTypes.Clientbound.SET_DEFAULT_SPAWN_POSITION; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("pos", pos).with("angle", angle); }

    public static ClientboundSetDefaultSpawnPositionPacket of(PacketStruct f) { return new ClientboundSetDefaultSpawnPositionPacket((BlockPos) f.get("pos"), (Float) f.get("angle")); }
}
