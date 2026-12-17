// 핑. 클라이언트가 같은 id 의 pong 으로 답한다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPingPacket(int id) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundPingPacket> type() { return PacketTypes.Clientbound.PING; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", id); }

    public static ClientboundPingPacket of(PacketStruct f) { return new ClientboundPingPacket((Integer) f.get("id")); }
}
