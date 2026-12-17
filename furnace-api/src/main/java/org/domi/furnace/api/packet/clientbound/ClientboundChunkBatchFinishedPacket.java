// 청크 묶음 끝. batchSize 는 이 묶음에 보낸 청크 수.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundChunkBatchFinishedPacket(int batchSize) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundChunkBatchFinishedPacket> type() { return PacketTypes.Clientbound.CHUNK_BATCH_FINISHED; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("batch_size", batchSize); }

    public static ClientboundChunkBatchFinishedPacket of(PacketStruct f) { return new ClientboundChunkBatchFinishedPacket((Integer) f.get("batch_size")); }
}
