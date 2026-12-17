// 클라이언트가 보낸 블록 조작(번호 sequence)까지 서버가 처리했다는 확인. 클라이언트가 예측해 둔 블록을 그때 서버 값으로 맞춘다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundBlockChangedAckPacket(int sequence) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundBlockChangedAckPacket> type() { return PacketTypes.Clientbound.BLOCK_CHANGED_ACK; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("sequence", sequence); }

    public static ClientboundBlockChangedAckPacket of(PacketStruct f) { return new ClientboundBlockChangedAckPacket((Integer) f.get("sequence")); }
}
