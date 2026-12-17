// 엔티티 몸 방향만. yRot·xRot 은 각도 × 256 / 360 바이트(와이어 그대로). 머리 방향은 rotate_head.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundMoveEntityRotPacket(int entityId, byte yRot, byte xRot, boolean onGround) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundMoveEntityRotPacket> type() { return PacketTypes.Clientbound.MOVE_ENTITY_ROT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("entity_id", entityId).with("y_rot", yRot).with("x_rot", xRot).with("on_ground", onGround); }

    public static ClientboundMoveEntityRotPacket of(PacketStruct f) { return new ClientboundMoveEntityRotPacket((Integer) f.get("entity_id"), (Byte) f.get("y_rot"), (Byte) f.get("x_rot"), (Boolean) f.get("on_ground")); }
}
