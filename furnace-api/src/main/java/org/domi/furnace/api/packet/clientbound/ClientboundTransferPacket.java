// 다른 서버로 옮기라고 클라이언트에 알린다(host:port 로 다시 접속).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundTransferPacket(String host, int port) implements ClientboundPacket, FieldBacked {

    public ClientboundTransferPacket { Objects.requireNonNull(host, "host"); }

    @Override
    public PacketType<ClientboundTransferPacket> type() { return PacketTypes.Clientbound.TRANSFER; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("host", host).with("port", port); }

    public static ClientboundTransferPacket of(PacketStruct f) { return new ClientboundTransferPacket((String) f.get("host"), (Integer) f.get("port")); }
}
