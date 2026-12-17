// 월드 보더 중심 좌표.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetBorderCenterPacket(double centerX, double centerZ) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetBorderCenterPacket> type() { return PacketTypes.Clientbound.SET_BORDER_CENTER; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("new_center_x", centerX).with("new_center_z", centerZ); }

    public static ClientboundSetBorderCenterPacket of(PacketStruct f) { return new ClientboundSetBorderCenterPacket((Double) f.get("new_center_x"), (Double) f.get("new_center_z")); }
}
