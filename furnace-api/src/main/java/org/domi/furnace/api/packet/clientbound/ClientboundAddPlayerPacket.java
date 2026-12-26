// 다른 플레이어를 보이게 하기(1.20.1 은 플레이어만 add_entity 가 아니라 이 패킷을 쓴다). 스킨·이름은 앞서 보낸 player_info_update 의 uuid 로 찾는다.
// yRot·xRot 은 1/256 바퀴 단위다. 머리 방향은 rotate_head 를 따로 보낸다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.UUID;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundAddPlayerPacket(int entityId, UUID playerId, double x, double y, double z, byte yRot, byte xRot) implements ClientboundPacket, FieldBacked {

    public ClientboundAddPlayerPacket { Objects.requireNonNull(playerId, "playerId"); }

    @Override
    public PacketType<ClientboundAddPlayerPacket> type() { return PacketTypes.Clientbound.ADD_PLAYER; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("entity_id", entityId).with("player_id", playerId).with("x", x).with("y", y).with("z", z).with("y_rot", yRot).with("x_rot", xRot);
    }

    public static ClientboundAddPlayerPacket of(PacketStruct f) {
        return new ClientboundAddPlayerPacket((Integer) f.get("entity_id"), (UUID) f.get("player_id"), (Double) f.get("x"), (Double) f.get("y"), (Double) f.get("z"),
                (Byte) f.get("y_rot"), (Byte) f.get("x_rot"));
    }
}
