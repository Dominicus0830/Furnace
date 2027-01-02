// 엔티티 속도(블록/틱). 1.21.9 부터 보낼 때 가장 큰 축의 크기에 맞춰 축마다 15비트로 줄어든다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetEntityMotionPacket(int entityId, double velocityX, double velocityY, double velocityZ) implements ClientboundPacket {

    @Override
    public PacketType<ClientboundSetEntityMotionPacket> type() { return PacketTypes.Clientbound.SET_ENTITY_MOTION; }
}
