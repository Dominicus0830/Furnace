// 구성 단계로 돌아가라고 알린다(본문 없음).
package org.domi.furnace.api.packet.clientbound;


import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundStartConfigurationPacket() implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundStartConfigurationPacket> type() { return PacketTypes.Clientbound.START_CONFIGURATION; }

    @Override
    public PacketStruct fields() { return PacketStruct.of(); }

    public static ClientboundStartConfigurationPacket of(PacketStruct f) { return new ClientboundStartConfigurationPacket(); }
}
