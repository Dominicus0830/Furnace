// 엔티티 상대 이동(위치만). xa·ya·za 는 와이어 그대로 (새 좌표 − 옛 좌표) × 4096 — 한 번에 8칸 미만. 더 멀면 teleport_entity.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundMoveEntityPosPacket(int entityId, short xa, short ya, short za, boolean onGround) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundMoveEntityPosPacket> type() { return PacketTypes.Clientbound.MOVE_ENTITY_POS; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("entity_id", entityId).with("xa", xa).with("ya", ya).with("za", za).with("on_ground", onGround); }

    public static ClientboundMoveEntityPosPacket of(PacketStruct f) { return new ClientboundMoveEntityPosPacket((Integer) f.get("entity_id"), (Short) f.get("xa"), (Short) f.get("ya"), (Short) f.get("za"), (Boolean) f.get("on_ground")); }
}
