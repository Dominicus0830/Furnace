// S→C 엔티티 순간이동(clientbound teleport_entity): 위치·속도·회전과 상대 축 비트. 추적 중 위치 맞춤은 EntityPositionSync 가 한다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket")
public record TeleportEntity(int entityId, double x, double y, double z, double vx, double vy, double vz,
                             float yaw, float pitch, int relatives, boolean onGround) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_TELEPORT_ENTITY;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        SyncPlayerPosition.writeChange(buf, x, y, z, vx, vy, vz, yaw, pitch);
        buf.writeInt(relatives);
        buf.writeBoolean(onGround);
    }
}
