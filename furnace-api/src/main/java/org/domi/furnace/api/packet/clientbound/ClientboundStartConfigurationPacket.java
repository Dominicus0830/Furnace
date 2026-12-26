// 구성 단계로 돌아가라고 알린다(본문 없음). 1.20.1 에는 없는 패킷이라 보낼 수 없다(PacketService.isSupported 가 false).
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
