// 나침반·지도가 가리키는 기본 스폰: 차원과 자리, 방향(yaw·pitch 는 도). 나침반은 그 차원에서만 가리킨다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.GlobalPos;

public record ClientboundSetDefaultSpawnPositionPacket(String dimension, BlockPos pos, float yaw, float pitch) implements ClientboundPacket, FieldBacked {

    public ClientboundSetDefaultSpawnPositionPacket {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(pos, "pos");
    }

    @Override
    public PacketType<ClientboundSetDefaultSpawnPositionPacket> type() { return PacketTypes.Clientbound.SET_DEFAULT_SPAWN_POSITION; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("respawn_data", PacketStruct.of().with("global_pos", new GlobalPos(dimension, pos)).with("yaw", yaw).with("pitch", pitch));
    }

    public static ClientboundSetDefaultSpawnPositionPacket of(PacketStruct f) {
        PacketStruct d = (PacketStruct) f.get("respawn_data");
        GlobalPos g = (GlobalPos) d.get("global_pos");
        return new ClientboundSetDefaultSpawnPositionPacket(g.dimension(), g.pos(), (Float) d.get("yaw"), (Float) d.get("pitch"));
    }
}
