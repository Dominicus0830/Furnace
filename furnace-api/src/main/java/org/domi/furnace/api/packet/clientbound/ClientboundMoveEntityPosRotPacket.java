// 엔티티 상대 이동 + 몸 방향. xa·ya·za 는 (새 좌표 − 옛 좌표) × 4096, yRot·xRot 은 각도 × 256 / 360 바이트(와이어 그대로).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundMoveEntityPosRotPacket(int entityId, short xa, short ya, short za, byte yRot, byte xRot, boolean onGround) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundMoveEntityPosRotPacket> type() { return PacketTypes.Clientbound.MOVE_ENTITY_POS_ROT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("entity_id", entityId).with("xa", xa).with("ya", ya).with("za", za).with("y_rot", yRot).with("x_rot", xRot).with("on_ground", onGround); }

    public static ClientboundMoveEntityPosRotPacket of(PacketStruct f) { return new ClientboundMoveEntityPosRotPacket((Integer) f.get("entity_id"), (Short) f.get("xa"), (Short) f.get("ya"), (Short) f.get("za"), (Byte) f.get("y_rot"), (Byte) f.get("x_rot"), (Boolean) f.get("on_ground")); }
}
