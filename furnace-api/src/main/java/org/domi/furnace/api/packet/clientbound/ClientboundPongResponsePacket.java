// 핑 응답(상태 조회 때 클라이언트가 보낸 시각을 그대로 돌려준다).
package org.domi.furnace.api.packet.clientbound;


import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPongResponsePacket(long time) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundPongResponsePacket> type() { return PacketTypes.Clientbound.PONG_RESPONSE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("time", time); }

    public static ClientboundPongResponsePacket of(PacketStruct f) { return new ClientboundPongResponsePacket((Long) f.get("time")); }
}
