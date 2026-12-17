// 연결 확인. 클라이언트가 같은 id 로 답한다(서버가 15초마다 보낸다 — 직접 보내면 서버의 시간 재기와 어긋날 수 있다).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundKeepAlivePacket(long id) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundKeepAlivePacket> type() { return PacketTypes.Clientbound.KEEP_ALIVE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", id); }

    public static ClientboundKeepAlivePacket of(PacketStruct f) { return new ClientboundKeepAlivePacket((Long) f.get("id")); }
}
