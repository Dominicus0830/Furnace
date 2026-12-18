// 청크의 바이옴만 다시 보낸다(/fillbiome 등). 항목 = 청크 위치(ChunkPos.asLong)와 섹션별 바이옴 컨테이너를 이은 바이트.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundChunksBiomesPacket(List<ChunkBiomeData> chunks) implements ClientboundPacket, FieldBacked {

    /** 청크 하나의 바이옴 바이트. buffer 는 안쪽 복사본을 쓴다. */
    public record ChunkBiomeData(long pos, byte[] buffer) {
        public ChunkBiomeData { buffer = Objects.requireNonNull(buffer, "buffer").clone(); }

        @Override
        public byte[] buffer() { return buffer.clone(); }

        @Override
        public boolean equals(Object o) { return o instanceof ChunkBiomeData c && pos == c.pos && Arrays.equals(buffer, c.buffer); }

        @Override
        public int hashCode() { return Long.hashCode(pos) * 31 + Arrays.hashCode(buffer); }
    }

    public ClientboundChunksBiomesPacket { chunks = List.copyOf(Objects.requireNonNull(chunks, "chunks")); }

    @Override
    public PacketType<ClientboundChunksBiomesPacket> type() { return PacketTypes.Clientbound.CHUNKS_BIOMES; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (ChunkBiomeData c : chunks) l.add(PacketStruct.of().with("pos", c.pos()).with("buffer", c.buffer()));
        return PacketStruct.of().with("chunk_biome_data", l);
    }

    public static ClientboundChunksBiomesPacket of(PacketStruct f) {
        List<ChunkBiomeData> l = new ArrayList<>();
        for (Object o : (List<?>) f.get("chunk_biome_data")) {
            PacketStruct s = (PacketStruct) o;
            l.add(new ChunkBiomeData((Long) s.get("pos"), (byte[]) s.get("buffer")));
        }
        return new ClientboundChunksBiomesPacket(l);
    }
}
