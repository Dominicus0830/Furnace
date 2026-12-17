// 청크 묶음 보내기 시작(본문 없음). 클라이언트가 묶음 끝에서 받은 속도를 알려 준다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundChunkBatchStartPacket() implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundChunkBatchStartPacket> type() { return PacketTypes.Clientbound.CHUNK_BATCH_START; }

    @Override
    public PacketStruct fields() { return PacketStruct.of(); }

    public static ClientboundChunkBatchStartPacket of(PacketStruct f) { return new ClientboundChunkBatchStartPacket(); }
}
