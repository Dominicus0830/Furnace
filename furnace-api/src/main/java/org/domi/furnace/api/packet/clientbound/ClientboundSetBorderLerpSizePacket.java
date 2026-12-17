// 월드 보더를 oldSize 에서 newSize 로 lerpTimeMillis(밀리초) 동안 천천히 바꾼다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetBorderLerpSizePacket(double oldSize, double newSize, long lerpTimeMillis) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetBorderLerpSizePacket> type() { return PacketTypes.Clientbound.SET_BORDER_LERP_SIZE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("old_size", oldSize).with("new_size", newSize).with("lerp_time", lerpTimeMillis); }

    public static ClientboundSetBorderLerpSizePacket of(PacketStruct f) { return new ClientboundSetBorderLerpSizePacket((Double) f.get("old_size"), (Double) f.get("new_size"), (Long) f.get("lerp_time")); }
}
