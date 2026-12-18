// 청크 한 개(블록·바이옴 섹션 바이트, 높이 지도, 블록 엔티티)와 그 빛. 안쪽 모양은 구조체로 둔다:
// chunkData = {heightmaps(NBT), buffer(byte[]), block_entities_data(목록)}, lightData 는 {@link ClientboundLightUpdatePacket} 와 같다.
// 틀린 값은 보낼 때 코덱이 거절한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundLevelChunkWithLightPacket(int x, int z, PacketStruct chunkData, PacketStruct lightData) implements ClientboundPacket, FieldBacked {

    public ClientboundLevelChunkWithLightPacket {
        Objects.requireNonNull(chunkData, "chunkData");
        Objects.requireNonNull(lightData, "lightData");
    }

    @Override
    public PacketType<ClientboundLevelChunkWithLightPacket> type() { return PacketTypes.Clientbound.LEVEL_CHUNK_WITH_LIGHT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("x", x).with("z", z).with("chunk_data", chunkData).with("light_data", lightData); }

    public static ClientboundLevelChunkWithLightPacket of(PacketStruct f) {
        return new ClientboundLevelChunkWithLightPacket((Integer) f.get("x"), (Integer) f.get("z"), (PacketStruct) f.get("chunk_data"), (PacketStruct) f.get("light_data"));
    }
}
