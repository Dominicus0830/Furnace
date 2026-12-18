// 청크의 빛만 다시 보낸다. lightData 는 {sky_y_mask, block_y_mask, empty_sky_y_mask, empty_block_y_mask(long[]), sky_updates, block_updates(각 2048바이트 목록)} 구조체.
// 마스크 비트 수와 목록 길이가 맞지 않거나 조각이 2048바이트가 아니면 보낼 때 코덱이 거절한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundLightUpdatePacket(int x, int z, PacketStruct lightData) implements ClientboundPacket, FieldBacked {

    public ClientboundLightUpdatePacket { Objects.requireNonNull(lightData, "lightData"); }

    @Override
    public PacketType<ClientboundLightUpdatePacket> type() { return PacketTypes.Clientbound.LIGHT_UPDATE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("x", x).with("z", z).with("light_data", lightData); }

    public static ClientboundLightUpdatePacket of(PacketStruct f) { return new ClientboundLightUpdatePacket((Integer) f.get("x"), (Integer) f.get("z"), (PacketStruct) f.get("light_data")); }
}
