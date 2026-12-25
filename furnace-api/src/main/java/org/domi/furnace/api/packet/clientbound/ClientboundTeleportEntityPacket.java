// 엔티티 순간이동. 각도는 도, 속도는 틱당 블록이다. relatives 에 든 값은 지금 값에 더하는 상대값이다.
// 평소 위치 맞춤은 entity_position_sync 로 나가고, 이 패킷은 상대값이 있는 순간이동에 쓴다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Set;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundTeleportEntityPacket(int entityId, double x, double y, double z, double velocityX, double velocityY, double velocityZ,
                                              float yaw, float pitch, Set<ClientboundPlayerPositionPacket.Relative> relatives, boolean onGround)
        implements ClientboundPacket {

    public ClientboundTeleportEntityPacket { relatives = Set.copyOf(relatives); }

    /** 절대 위치·방향(속도 0). */
    public ClientboundTeleportEntityPacket(int entityId, double x, double y, double z, float yaw, float pitch, boolean onGround) {
        this(entityId, x, y, z, 0, 0, 0, yaw, pitch, Set.of(), onGround);
    }

    @Override
    public PacketType<ClientboundTeleportEntityPacket> type() { return PacketTypes.Clientbound.TELEPORT_ENTITY; }
}
