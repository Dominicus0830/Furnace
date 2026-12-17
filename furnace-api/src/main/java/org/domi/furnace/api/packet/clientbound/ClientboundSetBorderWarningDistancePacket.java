// 월드 보더 경고 거리(블록).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetBorderWarningDistancePacket(int warningBlocks) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetBorderWarningDistancePacket> type() { return PacketTypes.Clientbound.SET_BORDER_WARNING_DISTANCE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("warning_blocks", warningBlocks); }

    public static ClientboundSetBorderWarningDistancePacket of(PacketStruct f) { return new ClientboundSetBorderWarningDistancePacket((Integer) f.get("warning_blocks")); }
}
