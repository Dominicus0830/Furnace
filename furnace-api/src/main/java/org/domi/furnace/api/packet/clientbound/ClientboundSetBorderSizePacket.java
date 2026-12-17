// 월드 보더 크기를 바로 바꾼다(한 변 길이, 블록).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetBorderSizePacket(double size) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetBorderSizePacket> type() { return PacketTypes.Clientbound.SET_BORDER_SIZE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("size", size); }

    public static ClientboundSetBorderSizePacket of(PacketStruct f) { return new ClientboundSetBorderSizePacket((Double) f.get("size")); }
}
